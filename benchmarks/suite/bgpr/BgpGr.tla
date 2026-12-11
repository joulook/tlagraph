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
BGP Graceful Restart (GR) Specification Library

This TLA+ specification models the behaviour of BGP speakers implementing RFC 4724
"Graceful Restart Mechanism for BGP". It formally defines the state transitions and
message handling for both restarting and receiving speakers during graceful restart procedures.

The specification uses Apalache-compatible type annotations and supports model checking
with both TLC and Apalache. It includes configurable parameters for route prefixes,
restart behaviour, and debugging constraints.
*)

------------------------------- MODULE BgpGr -------------------------------
EXTENDS Integers, Sequences, FiniteSets, TLC, Option, Variants

(*
  Apalache recommends that type aliases be introduced via a dummy
  operator like this one.
  https://apalache-mc.org/docs/adr/002adr-types.html#24-introducing-and-using-type-aliases

  Globally unique speaker IDs
  @typeAlias: speakerID = Int;

  Adj-RIB: per-peer list of route prefixes
  peers -> sets of route prefixes
  @typeAlias: adjRIB = $speakerID -> Set(ROUTEPREFIX);

  Local-RIB: modelled as a list of prefixes
  @typeAlias: localRIB = Set(ROUTEPREFIX);

  Incoming message type that can be route advertisement, EOR, or OpenGR messages.
  The peer which sent the message is determined by the queue structure.
  @typeAlias: incomingMsg = RouteMsg(ROUTEPREFIX) | EORMsg(UNIT) | OpenMsg(UNIT);
*)
BgpGr_typedefs == TRUE

\* Helper constant for typing.
\* @type: $incomingMsg;
EORMsgUnit == Variant("EORMsg", UNIT)
\* Helper constant for typing.
\* @type: $incomingMsg;
OpenMsgUnit == Variant("OpenMsg", UNIT)

\* Construct an empty Adj-RIB using the given peer list.
\* @type: Set($speakerID) => $adjRIB;
emptyAdjRIB(peerList) == [x \in peerList |-> {}]

\* Abstract set of all possible routes
CONSTANT
  \* @type: Set(ROUTEPREFIX);
  RoutePrefixes

\* 17 route prefixes chosen ad-hoc as a small-ish number for simulation
\* purposes only.

\* TLC's constant assignment capabilities are quite limited :-(
\* https://groups.google.com/g/tlaplus/c/wKi26RAmFpg/m/gZnZ3tmUCwAJ
RoutePrefixesDemo == 1..20
ConstInit ==
  /\ RoutePrefixes = {"1_OF_ROUTEPREFIX", "2_OF_ROUTEPREFIX", "3_OF_ROUTEPREFIX", "4_OF_ROUTEPREFIX", "5_OF_ROUTEPREFIX", "6_OF_ROUTEPREFIX", "7_OF_ROUTEPREFIX", "8_OF_ROUTEPREFIX", "9_OF_ROUTEPREFIX", "10_OF_ROUTEPREFIX", "11_OF_ROUTEPREFIX", "12_OF_ROUTEPREFIX", "13_OF_ROUTEPREFIX", "14_OF_ROUTEPREFIX", "15_OF_ROUTEPREFIX", "16_OF_ROUTEPREFIX", "17_OF_ROUTEPREFIX", "18_OF_ROUTEPREFIX", "19_OF_ROUTEPREFIX", "20_OF_ROUTEPREFIX"}

\* Helper operator to extend the domain of a function, as EXCEPT cannot do that.
\* @type: ((a -> b), a, b) => (a -> b);
extendDomain(f, key, value) == [x \in (DOMAIN f) \cup {key} |-> IF x = key THEN value ELSE f[x]]

(*
Apalache type checker rejects this, as it is unable to unify (Int -> a) to Seq(a)

\* Helper from https://github.com/tlaplus/CommunityModules/blob/a80a246/modules/Functions.tla#L108
\* @type: (a -> b) => Bool;
IsInjectiveH(f) == \A a,b \in DOMAIN f : f[a] = f[b] => a = b
\* Helper from https://github.com/tlaplus/CommunityModules/blob/a80a246/modules/SequencesExt.tla#L26C1-L27C57
\* @type: Set(a) => Seq(a);
SetToSeqHelper(S) == CHOOSE f \in [1..Cardinality(S) -> S] : IsInjectiveH(f)
*)

\* **********
\* Speaker variables
\* **********

(* GROUP speakerStateVars *)
VARIABLES
  \* List of GR capable peers
  \* @type: $speakerID -> Set($speakerID);
  speakerPeersGr,
  \* List of locally-originated prefixes
  \* @type: $speakerID -> Set(ROUTEPREFIX);
  speakerLocalPrefixes,
  \* List of active non-stale prefixes
  \* @type: $speakerID -> $adjRIB;
  speakerAdjRIBInActive,
  \* List of stale prefixes
  \* @type: $speakerID -> $adjRIB;
  speakerAdjRIBInStale,

  \* List of routes to advertise, after route selection.
  \* @type: $speakerID -> $adjRIB;
  speakerAdjRIBOut,
  \* List of routes already advertised.
  \* @type: $speakerID -> $adjRIB;
  speakerAdjRIBOutAlreadyAdvertised,
  \* List of peer speakers where we've already sent an EOR.
  \* @type: $speakerID -> Set($speakerID);
  speakerAdvertiseSentEOR,
  \* Whether to advertise routes to peers.
  \* @type: $speakerID -> Bool;
  speakerAdvertiseEnabled,

  \* Represent Local-RIB by all the prefixes we know.
  \* @type: $speakerID -> $localRIB;
  speakerLocalRIB,

  \* List of peers where we've received End-of-RIB.
  \* Used during restarting.
  \* @type: $speakerID -> Set($speakerID);
  speakerRoutesEndOfRIBReceived,

  \* List of peers who have restarted.
  \* Used to model state during Receiving Speaker procedures.
  \* Models that this peer's "Restart Time" timer is currently ticking.
  \* @type: $speakerID -> Set($speakerID);
  speakerRestartingPeers
(* ENDGROUP *)

\* Apalache support for grouped variables is buggy, so do a light
\* pre-processing.
\* https://github.com/apalache-mc/apalache/issues/3143
speakerStateVars ==
(* MACROGROUP(speakerStateVars) *)
<<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerAdjRIBOut, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerLocalRIB, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>>
(* ENDMACROGROUP *)

\* Variables used to model incoming messages.
(* GROUP speakerIncomingVars *)
VARIABLES
  \* Each speaker has an incoming FIFO queue for each of its peers.
  \* Models TCP FIFO behaviour which is what BGP uses.
  \* @type: $speakerID -> ($speakerID -> Seq($incomingMsg));
  speakerIncomingQueue
(* ENDGROUP *)

\* @type: <<$speakerID -> ($speakerID -> Seq($incomingMsg))>>;
speakerIncomingVars ==
(* MACROGROUP(speakerIncomingVars) *)
<<speakerIncomingQueue>>
(* ENDMACROGROUP *)

SpeakerInitIncoming(speakers) ==
  /\ speakerIncomingQueue = [ x \in speakers |-> [ y \in {} |-> <<>> ] ]

\* Variables used for debugging only.
(* GROUP speakerDebugVars *)
VARIABLES
  \* Debugging variable used to keep track of the last action that
  \* happened. Does not model any actual state.
  \* @type: <<$speakerID, Str>>;
  lastAction,
  \* @type: $speakerID -> Str;
  speakerPc
(* ENDGROUP *)

\* @type: <<$speakerID -> Str>>;
speakerDebugVarsWithoutLastAction == <<speakerPc>>

\* Bizarre TLA+ syntax for groups of vars
\* http://learntla.com/topics/tips.html#managing-unchanged
\*speakerDebugVars == speakerDebugVarsWithoutLastAction \o <<lastAction>> <-- wrong
\* Even then, Apalache support for grouped variables is buggy, so do a
\* light pre-processing.
\* https://github.com/apalache-mc/apalache/issues/3143
\*speakerDebugVars == <<speakerDebugVarsWithoutLastAction, lastAction>>
speakerDebugVars == <<speakerPc, lastAction>>

(*
  Note: we use `self` as the speaker identifer from PlusCal's use of
  `self`. See below:
  https://lamport.azurewebsites.net/tla/p-manual.pdf (p17)
*)

\* Helper to clear the EOR flags used during GR.
ClearEORReceived(self) ==
  speakerRoutesEndOfRIBReceived' =
    [speakerRoutesEndOfRIBReceived EXCEPT ![self] = {}]

\* Speaker state invariants
SpeakerInvariant(self) ==
  \* FOR DEBUG ONLY to bound the search
  \* https://learntla.com/topics/unbound-models.html#tlcget
  \*/\ TLCGet("level") < 15

  \* Speaker should not peer with itself
  /\ self \notin speakerPeersGr[self]

  \* Peer list in variables e.g. RIB tables should be consistent
  /\ DOMAIN speakerAdjRIBInActive[self] = speakerPeersGr[self]
  /\ DOMAIN speakerAdjRIBInStale[self] = speakerPeersGr[self]
  /\ DOMAIN speakerAdjRIBOut[self] = speakerPeersGr[self]
  /\ DOMAIN speakerAdjRIBOutAlreadyAdvertised[self] = speakerPeersGr[self]

  \* A route cannot be stale and non-stale at the same time
  /\ (\A peer \in speakerPeersGr[self]:
    (speakerAdjRIBInActive[self][peer] \intersect speakerAdjRIBInStale[self][peer] = {}))

  \* We should not advertise a route that we didn't intend to
  \* EDIT this rule doesn't work because sometimes we already advertised to the peer, but they maybe sent us an advertising for that route before we processed it
  \* This is to avoid the issue of advertising a route back to the same
  \* speaker who advertised it to us.
  \* /\ (\A peer \in speakerPeersGr[self]:
  \*  speakerAdjRIBOut[self][peer] \subseteq speakerAdjRIBOutAlreadyAdvertised[self][peer])

\* Apalache support for grouped variables is buggy, so do a
\* light pre-processing.
\* https://github.com/apalache-mc/apalache/issues/3143
\*speakerVars == <<speakerStateVars, speakerIncomingVars, speakerDebugVars>>
speakerVars ==
(* MACROGROUP(all) *)
<<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerAdjRIBOut, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerLocalRIB, speakerRoutesEndOfRIBReceived, speakerRestartingPeers, speakerIncomingQueue, lastAction, speakerPc>>
(* ENDMACROGROUP *)

SpeakerInit(speakers) ==
  /\ speakerPeersGr = [ x \in speakers |-> {} ]
  /\ speakerLocalPrefixes = [ x \in speakers |-> {} ]
  /\ speakerAdjRIBInActive = [ x \in speakers |-> emptyAdjRIB({}) ]
  /\ speakerAdjRIBInStale = [ x \in speakers |-> emptyAdjRIB({}) ]
  /\ speakerAdjRIBOut = [ x \in speakers |-> emptyAdjRIB({}) ]
  /\ speakerAdjRIBOutAlreadyAdvertised = [ x \in speakers |-> emptyAdjRIB({}) ]
  /\ speakerAdvertiseSentEOR = [ x \in speakers |-> {} ]
  /\ speakerAdvertiseEnabled = [ x \in speakers |-> TRUE ]
  /\ speakerLocalRIB = [ x \in speakers |-> {} ]
  /\ speakerRoutesEndOfRIBReceived = [ x \in speakers |-> {} ]
  /\ speakerRestartingPeers = [ x \in speakers |-> {} ]
  /\ speakerPc = [ x \in speakers |-> "Idle" ]

\* Helper operator to determine a peer that have still unadvertised
\* routes in the Adj-RIB-Out.
\* @type: $speakerID => Some($speakerID) | None(UNIT);
speakerMissingRoutePeer(self) ==
  LET
    peers == { p \in speakerPeersGr[self]:
      speakerAdjRIBOut[self][p] /=
      speakerAdjRIBOutAlreadyAdvertised[self][p] }
  IN
    IF (peers /= {})
    THEN Some(Guess(peers))
    ELSE None

\* Helper operator to pick out a route not yet advertised to the peer.
\* @type: ($speakerID, $speakerID) => Some(ROUTEPREFIX) | None(UNIT);
speakerMissingRoutePeerRoute(self, peer) ==
 LET routeDiff == (speakerAdjRIBOut[self][peer] \ speakerAdjRIBOutAlreadyAdvertised[self][peer]) IN
   IF routeDiff = {} THEN None ELSE Some(CHOOSE r \in routeDiff: TRUE)

\* Helper operator to pick out a not-yet-advertised (peer, route) pair.
\* @type: $speakerID => Some(<<$speakerID, ROUTEPREFIX>>) | None(UNIT);
speakerGetRouteToAdvertise(self) ==
  LET peerQ == speakerMissingRoutePeer(self) IN
  IF IsNone(peerQ) THEN None ELSE (
    LET
      peer == OptionGetOrElse(peerQ, self)
      \* This needs a manual annotation due to https://github.com/apalache-mc/apalache/issues/3116
      \* Very frustrating/confusing
      \* @type: UNIT => Some(<<$speakerID, ROUTEPREFIX>>) | None(UNIT);
      caseNone(u) == None
    IN
    OptionCase(speakerMissingRoutePeerRoute(self, peer),
      \* @type: ROUTEPREFIX => Some(<<$speakerID, ROUTEPREFIX>>) | None(UNIT);
      LAMBDA route: Some(<<peer, route>>),
      caseNone
    )
  )

\* Get the set of speakers with missing EORs.
\* @type: $speakerID => Set($speakerID);
speakerGetMissingEORs(self) == { peer \in speakerPeersGr[self] :
  \* Peer is fully advertised-to
  /\ (speakerAdjRIBOut[self][peer] \ speakerAdjRIBOutAlreadyAdvertised[self][peer]) = {}
  \* We haven't already sent an EOR to this peer
  /\ peer \notin speakerAdvertiseSentEOR[self]
}

(*
https://github.com/apalache-mc/apalache/issues/2826

speakerGetRouteToAdvertiseBroken(self) ==
  OptionCase(speakerMissingRoutePeer(self),
    LAMBDA peer: OptionCase(speakerMissingRoutePeerRoute(self, peer),
      \* type: ROUTEPREFIX => Some(<<$speakerID, ROUTEPREFIX>>) | None(UNIT);
      LAMBDA route: Some(<<peer, route>>),
      LAMBDA u: None
    ),
    LAMBDA u: None
  )
*)

\* Route selection to create new Local-RIB.
\* Modelled as just taking all the active routes and local prefixes.
\* Inputs: AdjRIBInActive and LocalPrefixes
\* Returns new Local-RIB.
\* @type: ($adjRIB, Set(ROUTEPREFIX)) => $localRIB;
speakerRouteSelection(adjRIBInActive, localPrefixes) == (UNION { adjRIBInActive[peer] : peer \in DOMAIN adjRIBInActive }) \union localPrefixes

\* Outbound policy processing.
\* Naive Adj-RIB-Out modelling: take all locally-applied routes and exclude routes that came from that peer.
\* NOTE: does not model policies dropping prefixes at all
\* Inputs: AdjRIBInActive and LocalPrefixes
\* @type: ($adjRIB, Set(ROUTEPREFIX)) => $adjRIB;
speakerOutboundProcessing(adjRIBInActive, localPrefixes) == [ peer \in DOMAIN adjRIBInActive |-> speakerRouteSelection(adjRIBInActive, localPrefixes) \ adjRIBInActive[peer] ]

\* Connect two speakers.
\* TODO: this currently assumes GR capabilities
\* Models a BGP OPEN message.
\* Manually trigger this to simulate manually configured peers.
SpeakerOpen(peer1, peer2) ==
/\ speakerPeersGr' = [speakerPeersGr EXCEPT
     ![peer1] = @ \union {peer2},
     ![peer2] = @ \union {peer1}
   ]
/\ speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT
     ![peer1] = extendDomain(@, peer2, {}),
     ![peer2] = extendDomain(@, peer1, {})
   ]
/\ speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT
     ![peer1] = extendDomain(@, peer2, {}),
     ![peer2] = extendDomain(@, peer1, {})
   ]
/\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT
     ![peer1] = extendDomain(@, peer2, {}),
     ![peer2] = extendDomain(@, peer1, {})
   ]
/\ speakerAdjRIBOutAlreadyAdvertised' = [speakerAdjRIBOutAlreadyAdvertised EXCEPT
     ![peer1] = extendDomain(@, peer2, {}),
     ![peer2] = extendDomain(@, peer1, {})
   ]
/\ speakerIncomingQueue' = [speakerIncomingQueue EXCEPT
     ![peer1] = extendDomain(@, peer2, <<>>),
     ![peer2] = extendDomain(@, peer1, <<>>)
   ]
/\ UNCHANGED <<speakerLocalPrefixes, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerLocalRIB, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>>
/\ UNCHANGED speakerDebugVarsWithoutLastAction
/\ lastAction' = <<peer1, "SpeakerOpen">>

\* Add a local prefix to a speaker.
\* Perform route selection right away.
SpeakerAddLocalPrefix(self, prefix) ==
  LET newLocalPrefixes == speakerLocalPrefixes[self] \union {prefix} IN
  /\ speakerLocalPrefixes' = [speakerLocalPrefixes EXCEPT ![self] = newLocalPrefixes]
  /\ speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = speakerRouteSelection(speakerAdjRIBInActive[self], newLocalPrefixes)]
  /\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = speakerOutboundProcessing(speakerAdjRIBInActive[self], newLocalPrefixes)]
  /\ UNCHANGED <<speakerPeersGr, speakerAdjRIBInActive,  speakerAdjRIBInStale, speakerAdjRIBOutAlreadyAdvertised,  speakerAdvertiseSentEOR,  speakerAdvertiseEnabled, speakerRoutesEndOfRIBReceived,  speakerRestartingPeers>>
  /\ UNCHANGED speakerIncomingVars
  \*/\ UNCHANGED speakerPc
  /\ UNCHANGED speakerDebugVarsWithoutLastAction
  /\ lastAction' = <<self, "SpeakerAddLocalPrefix">>

\* EW: TODO - model route withdrawal

\* Perform route selection if enabled
SpeakerPerformRouteSelection(self) ==
  LET
    localRIB == speakerRouteSelection(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
    adjRIBOut == speakerOutboundProcessing(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
  IN
  speakerAdvertiseEnabled[self] = TRUE /\
  speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = localRIB] /\
  speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = adjRIBOut] /\
  lastAction' = <<self, "SpeakerPerformRouteSelection">> /\
  UNCHANGED << speakerPc, speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerRoutesEndOfRIBReceived, speakerRestartingPeers, speakerIncomingQueue >>

\* Helper: Process an incoming route message.
\* Updates Adj-RIB-In, performs route selection, and updates Adj-RIB-Out.
\* @type: ($speakerID, $speakerID, ROUTEPREFIX) => Bool;
processRouteMessage(self, origin, route) ==
  LET
    adjRIBInActiveNew == [speakerAdjRIBInActive[self] EXCEPT ![origin] = @ \union {route}]
    localRIB == speakerRouteSelection(adjRIBInActiveNew, speakerLocalPrefixes[self])
    adjRIBOut == speakerOutboundProcessing(adjRIBInActiveNew, speakerLocalPrefixes[self])
  IN
  \* Add peer+route to active and remove from stale list
  /\ speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT ![self] = adjRIBInActiveNew]
  /\ speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][origin] = @ \ {route} ]
  \* Route selection & outbound processing
  /\ speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = localRIB]
  /\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = adjRIBOut]
  /\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>>

\* Helper: Process an EOR message when speaker is restarting.
\* Updates the EOR received list.
\* @type: ($speakerID, $speakerID) => Bool;
processEORMessageRestarting(self, eorPeer) ==
  /\ speakerRoutesEndOfRIBReceived' = [speakerRoutesEndOfRIBReceived EXCEPT ![self] = @ \union {eorPeer} ]
  /\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerAdjRIBOut, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerLocalRIB, speakerRestartingPeers>>

\* Helper: Process an EOR message when speaker is receiving (not restarting).
\* Clears stale routes and performs route selection.
\* @type: ($speakerID, $speakerID) => Bool;
processEORMessageReceiving(self, eorPeer) ==
  LET
    localRIB == speakerRouteSelection(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
    adjRIBOut == speakerOutboundProcessing(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
  IN
  /\ speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][eorPeer] = {}]
  /\ speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = @ \ {eorPeer}]
  /\ speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = localRIB]
  /\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = adjRIBOut]
  /\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerRoutesEndOfRIBReceived>>

\* Helper: Process an OpenGR message indicating a peer has restarted.
\* Marks peer's routes as stale and prepares for re-advertisement.
\* @type: ($speakerID, $speakerID) => Bool;
processOpenGRMessage(self, peer) ==
  LET
    \* Move all active routes from this peer to stale
    activeRoutes == speakerAdjRIBInActive[self][peer]
  IN
  \* Mark peer's routes as stale
  /\ speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT ![self][peer] = {}]
  /\ speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][peer] = @ \union activeRoutes]
  \* Add peer to list of restarting peers
  /\ speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = @ \union {peer}]
  \* Re-advertise routes and EOR
  /\ speakerAdjRIBOutAlreadyAdvertised' = [speakerAdjRIBOutAlreadyAdvertised EXCEPT ![self][peer] = {}]
  /\ speakerAdvertiseSentEOR' = [speakerAdvertiseSentEOR EXCEPT ![self] = @ \ {peer}]
  /\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBOut, speakerAdvertiseEnabled, speakerLocalRIB, speakerRoutesEndOfRIBReceived>>

\* Process an incoming route message from the queue.
SpeakerProcessRouteMessage(self) ==
  \* Check if there's a non-empty queue from some peer with a RouteMsg at the head
  /\ \E peer \in speakerPeersGr[self] :
     /\ Len(speakerIncomingQueue[self][peer]) > 0
     /\ VariantTag(Head(speakerIncomingQueue[self][peer])) = "RouteMsg"
     /\ LET
          msg == Head(speakerIncomingQueue[self][peer])
          route == VariantGetUnsafe("RouteMsg", msg)
        IN
        \* Pop the message from the queue
        /\ speakerIncomingQueue' = [speakerIncomingQueue EXCEPT ![self][peer] = Tail(@)]
        /\ processRouteMessage(self, peer, route)
        /\ lastAction' = <<self, "SpeakerProcessRouteMessage">>
        /\ UNCHANGED speakerDebugVarsWithoutLastAction

\* Process an incoming EOR message from the queue.
SpeakerProcessEOR(self) ==
  \* Check if there's a non-empty queue from some peer with an EORMsg at the head
  /\ \E peer \in speakerPeersGr[self] :
     /\ Len(speakerIncomingQueue[self][peer]) > 0
     /\ VariantTag(Head(speakerIncomingQueue[self][peer])) = "EORMsg"
     /\ LET
          msg == Head(speakerIncomingQueue[self][peer])
        IN
        /\ lastAction' = <<self, "SpeakerProcessEOR">>
        \* Pop the message from the queue
        /\ speakerIncomingQueue' = [speakerIncomingQueue EXCEPT ![self][peer] = Tail(@)]
        /\ IF speakerPc[self] = "GracefulRestarter" THEN
             processEORMessageRestarting(self, peer)
           ELSE
             processEORMessageReceiving(self, peer)
        /\ UNCHANGED speakerDebugVarsWithoutLastAction

\* Process an incoming OpenGR message from the queue.
SpeakerProcessOpenGR(self) ==
  \* Check if there's a non-empty queue from some peer with an OpenMsg at the head
  /\ \E peer \in speakerPeersGr[self] :
     /\ Len(speakerIncomingQueue[self][peer]) > 0
     /\ VariantTag(Head(speakerIncomingQueue[self][peer])) = "OpenMsg"
     /\ LET
          msg == Head(speakerIncomingQueue[self][peer])
        IN
        \* Pop the message from the queue
        /\ speakerIncomingQueue' = [speakerIncomingQueue EXCEPT ![self][peer] = Tail(@)]
        /\ processOpenGRMessage(self, peer)
        /\ lastAction' = <<self, "SpeakerProcessOpenGR">>
        /\ UNCHANGED speakerDebugVarsWithoutLastAction

\* Advertise any routes to peers
\* @type: $speakerID => Bool;
SpeakerAdvertiseRoute(self) ==
  LET
    prQ == speakerGetRouteToAdvertise(self)
    prQget == OptionGetOrElse(prQ, <<Guess(1..20), Guess(RoutePrefixes)>>)
    peer == prQget[1]
    route == prQget[2]
  IN

  \* If we are allowed to advertise at the moment
  speakerAdvertiseEnabled[self] = TRUE /\
  \* There is something to advertise
  IsSome(prQ) /\
  \* Then send to the peer's queue from this speaker
  speakerIncomingQueue' = [speakerIncomingQueue EXCEPT ![peer][self] = Append(@, Variant("RouteMsg", route))] /\
  \* Mark as sent
  speakerAdjRIBOutAlreadyAdvertised' = [speakerAdjRIBOutAlreadyAdvertised EXCEPT ![self][peer] = @ \union {route}] /\

  lastAction' = <<self, "SpeakerAdvertiseRoute">> /\
  UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerAdjRIBOut, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerLocalRIB, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>> /\
  UNCHANGED speakerDebugVarsWithoutLastAction

\* Send EOR marker to peers if needed.
\* FIXME: doing this with TLA+ idiomatic operators yields a weird error
\* module [...] is not properly indented inside conjunction or  disjunction list item
SpeakerAdvertiseEOR(self) ==
  \* If we are allowed to advertise at the moment
  speakerAdvertiseEnabled[self] = TRUE /\
  \* There is a peer that is missing EORs
  \E peer \in speakerGetMissingEORs(self): (
    \* Advertise to that peer's queue from this speaker
    (speakerIncomingQueue' = [speakerIncomingQueue EXCEPT ![peer][self] = Append(@, EORMsgUnit)]) /\
    \* Mark that it was sent
    (speakerAdvertiseSentEOR' = [speakerAdvertiseSentEOR EXCEPT ![self] = @ \union {peer}])
  ) /\
  lastAction' = <<self, "SpeakerAdvertiseEOR">> /\
  UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBInStale, speakerAdjRIBOut, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseEnabled, speakerLocalRIB, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>> /\
  UNCHANGED speakerDebugVarsWithoutLastAction

\* **********
\* Restarting Speaker procedures
\* **********

(*
  Speaker restarting

  FIXME: "module [...] is not properly indented inside conjunction or  disjunction list item" if we try to use idiomatic TLA+ /\ placement

  EW: how to model the trigger for restart
  EW: what if a speaker restarts with already stale routes?
  Just delete all stale routes
*)
SpeakerRestart(self) ==
  \* Mark that we are in GR mode now
  (speakerPc' = [speakerPc EXCEPT ![self] = "GracefulRestarter"]) /\

  \* Mark routes as stale when restarting
  (speakerAdjRIBInActive' = [speakerAdjRIBInActive EXCEPT ![self] = emptyAdjRIB(speakerPeersGr[self])]) /\
  (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self] = speakerAdjRIBInActive[self]]) /\

  \* During the restart process, prior to route selection, don't advertise
  (speakerAdvertiseEnabled' = [speakerAdvertiseEnabled EXCEPT ![self] = FALSE]) /\
  \* The Restarting Speaker must re-send EORs after advertising is re-enabled.
  speakerAdvertiseSentEOR' = [speakerAdvertiseSentEOR EXCEPT ![self] = {}] /\

  \* During the restart process, no routes to advertise
  \* "the speaker has no routes to advertise to its peers and no routes to update the forwarding state"
  (speakerAdjRIBOutAlreadyAdvertised' = [speakerAdjRIBOutAlreadyAdvertised EXCEPT ![self] = emptyAdjRIB(speakerPeersGr[self])]) /\

  \* Clear out EOR-received list
  ClearEORReceived(self) /\

  \* Clear state related to other peers
  speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = {}] /\

  \* Send re-OPEN messages to all peers
  (speakerIncomingQueue' = [p \in DOMAIN speakerIncomingQueue |->
    IF p \in speakerPeersGr[self] THEN
      \* Send message to peer that we restarted - append to the queue from this speaker to that peer
      [speakerIncomingQueue[p] EXCEPT ![self] = Append(@, OpenMsgUnit)]
    ELSE
      speakerIncomingQueue[p]
  ]) /\

  lastAction' = <<self, "SpeakerRestart">> /\
  UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBOut, speakerLocalRIB>>

\* End-of-RIB has been received from all GR peers.
\* Perform route selection immediately.
SpeakerRestartingEORAllReceived(self) ==
  LET
    localRIB == speakerRouteSelection(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
    adjRIBOut == speakerOutboundProcessing(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
  IN

  \* Only applicable if we are in GR
  /\ (speakerPc[self] = "GracefulRestarter")
  \* Check that we've received EOR from all GR peers.
  /\ (speakerRoutesEndOfRIBReceived[self] = speakerPeersGr[self])
  \* GR is complete.
  /\ (speakerPc' = [speakerPc EXCEPT ![self] = "Idle"])
  \* Clear out stale RIBs.
  /\ (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self] = emptyAdjRIB(speakerPeersGr[self])])
  \* Re-enable advertising.
  /\ (speakerAdvertiseEnabled' = [speakerAdvertiseEnabled EXCEPT ![self] = TRUE])
  \* Perform route selection.
  /\ speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = localRIB]
  /\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = adjRIBOut]
  /\ lastAction' = <<self, "SpeakerRestartingEORAllReceived">>
  /\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>>
  /\ UNCHANGED speakerIncomingVars

\* Model the state where timeout occurrs before we've received all End-of-RIBs from peers.
\* Perform route selection immediately.
\* FIXME this is substantially duplicative of SpeakerRestartingEORAllReceived()
\* except tht we don't "Check that we've received EOR from all GR peers"
\* How to DRY out?
SpeakerRestartingSelectionDeferralTimer(self) ==
  LET
    localRIB == speakerRouteSelection(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
    adjRIBOut == speakerOutboundProcessing(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
  IN

  \* Only applicable if we are in GR
  /\ (speakerPc[self] = "GracefulRestarter")
  \* GR is complete.
  /\ (speakerPc' = [speakerPc EXCEPT ![self] = "Idle"])
  \* Clear out stale RIBs.
  /\ (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self] = emptyAdjRIB(speakerPeersGr[self])])
  \* Re-enable advertising.
  /\ (speakerAdvertiseEnabled' = [speakerAdvertiseEnabled EXCEPT ![self] = TRUE])
  \* Perform route selection.
  /\ speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = localRIB]
  /\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = adjRIBOut]
  /\ lastAction' = <<self, "SpeakerRestartingSelectionDeferralTimer">>
  /\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerRoutesEndOfRIBReceived, speakerRestartingPeers>>
  /\ UNCHANGED speakerIncomingVars

\* **********
\* Receiving Speaker procedures
\* **********

\* Restarting peer did not send End-of-RIB in time.
\* Remove all of its routes.
\* Perform route selection immediately.
SpeakerReceivingPeerTimeout(self) ==
LET
  localRIB == speakerRouteSelection(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
  adjRIBOut == speakerOutboundProcessing(speakerAdjRIBInActive[self], speakerLocalPrefixes[self])
IN
\* Not a restarting GR speaker
/\ (speakerPc[self] /= "GracefulRestarter")
\* For modelling purposes, this could come from any restarting peer
/\ \E peer \in speakerRestartingPeers[self]: (
   \* Clear peer's stale routes
   /\ (speakerAdjRIBInStale' = [speakerAdjRIBInStale EXCEPT ![self][peer] = {}])

   \* Peer has completed restarting
   /\ speakerRestartingPeers' = [speakerRestartingPeers EXCEPT ![self] = @ \ {peer}]

   \* Perform route selection.
   /\ speakerLocalRIB' = [speakerLocalRIB EXCEPT ![self] = localRIB]
   /\ speakerAdjRIBOut' = [speakerAdjRIBOut EXCEPT ![self] = adjRIBOut]
  )
/\ lastAction' = <<self, "SpeakerReceivingPeerTimeout">>
/\ UNCHANGED <<speakerPeersGr, speakerLocalPrefixes, speakerAdjRIBInActive, speakerAdjRIBOutAlreadyAdvertised, speakerAdvertiseSentEOR, speakerAdvertiseEnabled, speakerRoutesEndOfRIBReceived>>
/\ UNCHANGED speakerIncomingVars
/\ UNCHANGED speakerDebugVarsWithoutLastAction

\* Message processing actions (FIFO order preserved by checking head of queue)
SpeakerProcessActions(self) ==
  \/ SpeakerProcessRouteMessage(self)
  \/ SpeakerProcessEOR(self)
  \/ SpeakerProcessOpenGR(self)

\* Message advertising actions
SpeakerAdvertiseActions(self) ==
  \/ SpeakerAdvertiseRoute(self)
  \/ SpeakerAdvertiseEOR(self)

\* Restarting Speaker actions
SpeakerRestartingActions(self) ==
  \/ SpeakerRestartingEORAllReceived(self)
  \/ SpeakerRestartingSelectionDeferralTimer(self)

\* Receiving Speaker actions
SpeakerReceivingActions(self) ==
  \/ SpeakerReceivingPeerTimeout(self)

Speaker(self) ==
  \/ SpeakerProcessActions(self)
  \/ SpeakerAdvertiseActions(self)
  \/ SpeakerRestartingActions(self)
  \/ SpeakerReceivingActions(self)
  \/ SpeakerRestart(self)
\* Unused: no random route selection for speakers
\* \/ SpeakerPerformRouteSelection(self)

vars == speakerVars

\* Some notions of strong fairness that make sense to make the simulation
\* converge.
SimulationFairness(speakers) ==
  \* Simulation: assume that incoming messages will eventually get processed
  /\ (\A s \in speakers: SF_vars(SpeakerProcessActions(s)))
  \* Simulation: assume that if we can advertise, we will eventually advertise
  /\ (\A s \in speakers: SF_vars(SpeakerAdvertiseActions(s)))

\* Temporal property that the routing table converges
\* "always eventually"/recurring liveness
\* NB the non-empty set check is a bit of a hack.
RoutingSync(speakers) == []<>(\A s \in speakers: speakerLocalRIB[s] = speakerLocalRIB[1] /\ speakerLocalRIB[1] /= {})

=============================================================================
