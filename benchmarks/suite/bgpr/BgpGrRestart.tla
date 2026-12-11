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

(*
Models a scenario with 2 speakers, and Speaker 1 undergoing GR.
*)
------------------------------- MODULE BgpGrRestart -------------------------------
EXTENDS Integers, Sequences, FiniteSets, TLC, Option, BgpGr

\* **********
\* Configuration Constants
\* **********

\* Set of speakers in the network
Speakers == {1, 2}

\* Derive routes from the library's RoutePrefixes
\* Use library pattern for route selection (see BgpGr for details due to Apalache limitations)
ps == RoutePrefixes
p1 == Guess(ps)
p2 == Guess(ps \ {p1})
p3 == Guess(ps \ {p1, p2})
p4 == Guess(ps \ {p1, p2, p3})

\* **********
\* State Invariants
\* **********

\* Main invariant combining speaker-specific invariants
MainInvariant ==
  /\ \A self \in Speakers: SpeakerInvariant(self)

VARIABLES
  \* Controls the initial setup phase
  \* @type: Str;
  simulationPhase

\* @type: Seq(Str);
simVars == <<simulationPhase>>

Init ==
  /\ SpeakerInit(Speakers)
  /\ SpeakerInitIncoming(Speakers)
  /\ simulationPhase = "Setup"
  /\ lastAction = <<-1, "Init">>

\* Setup all state variables:
\* Speaker 1 (prefix p1) and 2 (prefix p2) are connected
\*
SetupAction ==
  /\ simulationPhase = "Setup"
  /\ simulationPhase' = "Restarting"
  /\ speakerPeersGr' = (1 :> {2}) @@ (2 :> {1})
  /\ speakerLocalPrefixes' = (1 :> {p1}) @@ (2 :> {p2})
  /\ speakerLocalRIB' = (1 :> {p1}) @@ (2 :> {p2})
  /\ speakerAdjRIBOut' = (1 :> (2 :> {p1})) @@ (2 :> (1 :> {p2}))
  /\ speakerAdjRIBOutAlreadyAdvertised' = (1 :> (2 :> {p1})) @@ (2 :> (1 :> {p2}))
  /\ speakerAdjRIBInActive' = (1 :> (2 :> {})) @@ (2 :> (1 :> {}))
  /\ speakerAdjRIBInStale' = (1 :> (2 :> {})) @@ (2 :> (1 :> {}))
  /\ speakerAdvertiseSentEOR' = (1 :> {2}) @@ (2 :> {1})
  /\ speakerIncomingQueue' = (1 :> (2 :> <<>>)) @@ (2 :> (1 :> <<>>))
  \* FIXME this is ugly
  /\ UNCHANGED <<speakerRoutesEndOfRIBReceived, lastAction,
                 speakerAdvertiseEnabled,
                 speakerRestartingPeers,
                 speakerPc>>

RestartAction ==
  /\ simulationPhase = "Restarting"
  /\ simulationPhase' = "Running"
  /\ SpeakerRestart(1)

\* Modified sequence of actions to simplify this model
SpeakerLite(self) ==
  \/ SpeakerProcessActions(self)
  \/ SpeakerAdvertiseActions(self)

  \* No selection deferral timer
  \/ SpeakerRestartingEORAllReceived(self)
  \* \/ SpeakerRestartingSelectionDeferralTimer(self)

  \* No restart timer
  \* \/ SpeakerReceivingPeerTimeout(self)

  \* No uncontrolled restarts
  \*\/ SpeakerRestart(self)

\* Main simulation action using BgpGr library
SpeakerActions ==
  /\ simulationPhase = "Running"
  /\ \E speaker \in Speakers: SpeakerLite(speaker)
  /\ UNCHANGED simVars

Next ==
  \/ SetupAction
  \/ RestartAction
  \/ SpeakerActions
  \* Allow infinite stuttering to prevent deadlock
  \* \/ (UNCHANGED <<vars, simVars>>)

\* **********
\* Specification and Fairness
\* **********

Spec ==
  /\ Init
  /\ [][Next]_<<vars, simVars>>
  \* Ensure setup progresses
  /\ SF_<<vars, simVars>>(SetupAction)
  /\ SF_<<vars, simVars>>(RestartAction)
  \* Use fairness from the BgpGr library for simulation convergence
  /\ SimulationFairness(Speakers)

=============================================================================
