\* Copyright 2026 Google LLC
\*
\* Licensed under the Apache License, Version 2.0 (the "License");
\* you may not use this file except in compliance with the License.
\* You may obtain a copy of the License at
\*
\*     https://www.apache.org/licenses/LICENSE-2.0
\*
\* Unless required by applicable law or agreed to in writing, software
\* distributed under the License is distributed on an "AS IS" BASIS,
\* WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
\* See the License for the specific language governing permissions and
\* limitations under the License.

\* apalache-mc check --debug --cinit=ConstInit --inv=SpeakerInvariants BgpGrSingleSpeaker.tla
\* [tla2tools.jar] -config BgpGrSingleSpeaker.cfg -workers 6 BgpGrSingleSpeaker.tla [-dump dot,actionlabels out.dot]

------------------------------- MODULE BgpGrSingleSpeaker -------------------------------
EXTENDS Integers, Sequences, FiniteSets, TLC

(* EW: weird type aliasing syntax *)
(*
  Globally unique speaker IDs
  @typeAlias: speakerID = Int;

  Adj-RIB-In: per-peer list of route prefixes
  peers -> sets of route prefixes
  @typeAlias: adjRIBIn = $speakerID -> Set(ROUTEPREFIX);
*)
BgpGr_typedefs == TRUE

EmptyAdjRIBIn == [x \in {} |-> {}]

\* Abstract set of all possible routes
CONSTANT
  \* @type: Set(ROUTEPREFIX);
  RoutePrefixes

\* TLC's constant assignment capabilities are quite limited :-(
\* https://groups.google.com/g/tlaplus/c/wKi26RAmFpg/m/gZnZ3tmUCwAJ
RoutePrefixesDemo == 1..13

ConstInit ==
  /\ RoutePrefixes = {"1_OF_ROUTEPREFIX", "2_OF_ROUTEPREFIX", "3_OF_ROUTEPREFIX", "4_OF_ROUTEPREFIX", "5_OF_ROUTEPREFIX", "6_OF_ROUTEPREFIX", "7_OF_ROUTEPREFIX", "8_OF_ROUTEPREFIX", "9_OF_ROUTEPREFIX", "10_OF_ROUTEPREFIX", "11_OF_ROUTEPREFIX", "12_OF_ROUTEPREFIX", "13_OF_ROUTEPREFIX", "14_OF_ROUTEPREFIX", "15_OF_ROUTEPREFIX", "16_OF_ROUTEPREFIX", "17_OF_ROUTEPREFIX"}

\* **********
\* Speaker variables
\* **********

VARIABLES
  \* List of GR capable peers
  \* @type: $speakerID -> Set($speakerID);
  speakerPeersGr,
  \* List of active non-stale prefixes
  \* @type: $speakerID -> $adjRIBIn;
  speakerAdjRIBInActive,
  \* List of stale prefixes
  \* @type: $speakerID -> $adjRIBIn;
  speakerAdjRIBInStale,

  \* List of peers where we've received End-of-RIB.
  \* Used during restarting.
  \* @type: $speakerID -> Set($speakerID);
  speakerPeersEORReceived,

  \* List of peers who've restarted.
  \* Used as receiving speaker.
  \* @type: $speakerID -> Set($speakerID);
  speakerRestartingPeers

ClearEORReceived(self) ==
  (speakerPeersEORReceived' = [speakerPeersEORReceived EXCEPT ![self] = {}])

VARIABLES
  \* @type: $speakerID -> Str;
  speakerPc

\* Speaker state invariants
SpeakerInvariant(self) ==
  \* Speaker should not peer with itself
  self \notin speakerPeersGr[self] /\
  \* Peer list in active and stale should be the same
  (DOMAIN speakerAdjRIBInActive[self] = DOMAIN speakerAdjRIBInStale[self]) /\
  \A peer \in DOMAIN speakerAdjRIBInActive[self]:
    \* A route cannot be stale and non-stale at the same time
    (speakerAdjRIBInActive[self][peer] \intersect speakerAdjRIBInStale[self][peer] = {})

speakerVars == << speakerPc, speakerPeersGr, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerPeersEORReceived, speakerRestartingPeers >>

SpeakerInit(speakers) ==
  \*/\ speakerPeersGr = [ x \in speakers |-> {} ]
  /\ speakerAdjRIBInActive = [ x \in speakers |-> EmptyAdjRIBIn ]
  /\ speakerAdjRIBInStale = [ x \in speakers |-> EmptyAdjRIBIn ]
  /\ speakerPeersEORReceived = [ x \in speakers |-> {} ]
  /\ speakerRestartingPeers = [ x \in speakers |-> {} ]
  /\ speakerPc = [ x \in speakers |-> "Idle" ]

\* Speaker received a route from a peer
SpeakerReceiveRoute(self) ==
  (speakerPc[self] = "SpeakerRestarted") /\
  (\E peer \in speakerPeersGr[self]: \E route \in RoutePrefixes:
    \* Add peer+route to active and remove from stale list
    (speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT ![self][peer] = @ \union {route} ]) /\
    (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][peer] = @ \ {route} ])
  ) /\
  UNCHANGED <<speakerPc, speakerPeersGr, speakerPeersEORReceived, speakerRestartingPeers>>

\* **********
\* Restarting Speaker procedures
\* **********

(*
  Mark routes as stale when restarting

  EW: how to model the trigger for restart

  EW: what if a speaker restarts with already stale routes?
  Just delete all stale routes
*)
SpeakerRestartMarkAsStale(self) ==
  /\ (speakerPc[self] = "Idle")
  /\ (speakerPc' = [speakerPc EXCEPT ![self] = "SpeakerRestarted"])
  /\ (speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT ![self] = EmptyAdjRIBIn])
  /\ (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self] = speakerAdjRIBInActive[self]])
  /\ ClearEORReceived(self)
  /\ UNCHANGED <<speakerPeersGr, speakerRestartingPeers>>

(* EW: only consider End-of-RIB received from GR-capable peers *)
SpeakerRestartReceiveEndOfRIB(self) ==
  /\ (speakerPc[self] = "SpeakerRestarted")
  /\ (\E s \in speakerPeersGr[self] :
      \* Assume that the peer won't send duplicate EORs
      /\ s \notin speakerPeersEORReceived[self] 
      /\ speakerPeersEORReceived' = [
        speakerPeersEORReceived EXCEPT ![self] = speakerPeersEORReceived[self]
          \union {s}])
  /\ UNCHANGED <<
      speakerPc, speakerPeersGr, speakerAdjRIBInActive, speakerAdjRIBInStale,
      speakerRestartingPeers
    >>

\* End-of-RIB has been received from all GR peers
SpeakerRestartEORAllReceived(self) ==
  (speakerPc[self] = "SpeakerRestarted") /\
  (speakerPc' = [speakerPc EXCEPT ![self] = "Idle"]) /\
  (speakerPeersEORReceived[self] = speakerPeersGr[self]) /\
  (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self] = EmptyAdjRIBIn]) /\
  \* Clear EOR received bits.
  speakerPeersEORReceived' = [speakerPeersEORReceived EXCEPT ![self] = {}] /\
  UNCHANGED <<speakerPeersGr, speakerAdjRIBInActive, speakerRestartingPeers>>

\* Model the state where timeout occurs before we've received all End-of-RIBs
SpeakerRestartSelectionDeferralTimer(self) ==
  (speakerPc[self] = "SpeakerRestarted") /\
  (speakerPc' = [speakerPc EXCEPT ![self] = "Idle"]) /\
  (speakerPeersEORReceived[self] /= speakerPeersGr[self]) /\
  (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self] = EmptyAdjRIBIn]) /\
  \* Clear EOR received bits.
  speakerPeersEORReceived' = [speakerPeersEORReceived EXCEPT ![self] = {}] /\
  UNCHANGED <<speakerPeersGr, speakerAdjRIBInActive, speakerRestartingPeers>>

\* **********
\* Receiving Speaker procedures
\* **********

\* Peer restarted, mark its routes as stale, and wait for it to send updates and End-of-RIB
SpeakerRXPeerRestarted(self) ==
  \E peer \in speakerPeersGr[self]: (
   (speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT ![self][peer] = {}]) /\
   (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][peer] = speakerAdjRIBInActive[self][peer]]) /\
   (speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = @ \union {peer}])
  ) /\
  UNCHANGED <<speakerPeersGr, speakerPeersEORReceived, speakerPc>>

\* Restarting peer did not send End-of-RIB in time - remove all of its routes
SpeakerRXPeerTimeout(self) ==
  \E peer \in speakerRestartingPeers[self]: (
   (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][peer] = {}]) /\
   (speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = @ \ {peer}])
  ) /\
  UNCHANGED <<speakerPeersGr, speakerPeersEORReceived, speakerAdjRIBInActive, speakerPc>>

\* Received End-of-RIB from restarting peer as receiving speaker
SpeakerRXPeerGotEndOfRIB(self) ==
  \E peer \in speakerRestartingPeers[self]: (
   (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][peer] = {}]) /\
   (speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = @ \ {peer}])
  ) /\
  UNCHANGED <<speakerPeersGr, speakerPeersEORReceived, speakerAdjRIBInActive, speakerPc>>

Speaker(self) ==
\/ SpeakerReceiveRoute(self)
\/ SpeakerRestartMarkAsStale(self)
\/ SpeakerRestartReceiveEndOfRIB(self)
\/ SpeakerRestartEORAllReceived(self)
\/ SpeakerRestartSelectionDeferralTimer(self)
\/ SpeakerRXPeerRestarted(self)
\/ SpeakerRXPeerTimeout(self)
\/ SpeakerRXPeerGotEndOfRIB(self)

vars == speakerVars

\* **********
\* Simulation variables
\* **********

\* Simulation: 3 speakers all connected to each other
\*Speakers == {1, 2, 3}
Speakers == {1}

SpeakerInvariants == \A self \in Speakers: SpeakerInvariant(self)

Init ==
  /\ SpeakerInit(Speakers)
  \* Init speakerPeersGr since we don't model an OPEN here
  \* I hate TLA+ syntax...
  \*/\ speakerPeersGr = [1 |-> {2,3}, 2 |-> {1,3}, 3 |-> {1,2}]
  /\ speakerPeersGr = [i \in Speakers |-> IF i = 1 THEN {2, 3}
                                  ELSE IF i = 2 THEN {1, 3}
                                  ELSE {1, 2}]

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating ==
  /\ \A s \in Speakers: speakerPc[s] = "Done"
  /\ UNCHANGED vars

Next ==
  \/ (\E self \in Speakers: Speaker(self))
  \/ Terminating

Spec == Init /\ [][Next]_vars

\* Termination == <>(\A self \in ProcSet: pc[self] = "Done")

=============================================================================
