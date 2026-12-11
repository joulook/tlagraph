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
Two speakers exchanging routes
*)

------------------------------- MODULE BgpGrRouteAdvertisements -------------------------------
EXTENDS Integers, Sequences, FiniteSets, TLC, Option
,BgpGr

\* Get a set of unique routes
(*
Frustration: cannot use these constructs due to incomplete Apalache support
https://github.com/apalache-mc/apalache/issues/3149
UniqueRoutes == CHOOSE T \in SUBSET RoutePrefixes : Cardinality(T) = 8
*)
ps == RoutePrefixes
p1 == Guess(ps)
p2 == Guess(ps \ {p1})
p3 == Guess(ps \ {p1, p2})
p4 == Guess(ps \ {p1, p2, p3})
p5 == Guess(ps \ {p1, p2, p3, p4})
p6 == Guess(ps \ {p1, p2, p3, p4, p5})
p7 == Guess(ps \ {p1, p2, p3, p4, p5, p6})
p8 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7})
p9 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8})
p10 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8, p9})
p11 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8, p9, p10})
p12 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8, p9, p10, p11})
p13 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8, p9, p10, p11, p12})
p14 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8, p9, p10, p11, p12, p13})
p15 == Guess(ps \ {p1, p2, p3, p4, p5, p6, p7, p8, p9, p10, p11, p12, p13, p14})
UniqueRoutes == {p1,p2,p3,p4,p5,p6,p7,p8,p9,p10,p11,p12,p13,p14,p15}

\* **********
\* Simulation variables
\* **********

\* Simulation: 2 speakers connected to each other, each with some unique routes
Speakers == {1, 2}

Speaker1Routes == CHOOSE T \in SUBSET UniqueRoutes : Cardinality(T) = 1
Speaker2Routes == CHOOSE T \in SUBSET (UniqueRoutes \ Speaker1Routes) : Cardinality(T) = 0

SpeakerInvariants == \A self \in Speakers: SpeakerInvariant(self)

VARIABLES
  \* Used in the simulation to artificially run a few steps first
  \* to set up the network topology.
  \* @type: Str;
  initPc,
  \* Route prefixes of speaker1 to be added.
  \* @type: Set(ROUTEPREFIX);
  speaker1RoutesToAdd,
  \* Route prefixes of speaker2 to be added.
  \* @type: Set(ROUTEPREFIX);
  speaker2RoutesToAdd

simVars == <<initPc, speaker1RoutesToAdd, speaker2RoutesToAdd>>
UnchangedRouteVars == UNCHANGED <<speaker1RoutesToAdd, speaker2RoutesToAdd>>

RoutingInvariant == RoutingSync(Speakers)

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == \* /\ \A s \in Speakers: speakerPc[s] = "Done"
               /\ UNCHANGED vars
               /\ UNCHANGED simVars

Init ==
  /\ SpeakerInit(Speakers)
  /\ SpeakerInitIncoming(Speakers)
  /\ initPc = "Init"
  /\ lastAction = <<-1, "Init">>
  /\ speaker1RoutesToAdd = Speaker1Routes
  /\ speaker2RoutesToAdd = Speaker2Routes

InitActions ==
  \/ (initPc = "Init" /\ initPc' = "AddSpeaker1Routes" /\ UnchangedRouteVars /\ SpeakerOpen(1, 2))
  \/ (initPc = "AddSpeaker1Routes" /\ UNCHANGED <<initPc, speaker2RoutesToAdd>> /\ speaker1RoutesToAdd /= {} /\ 
      LET p == Guess(speaker1RoutesToAdd) IN
      /\ SpeakerAddLocalPrefix(1, p)
      /\ speaker1RoutesToAdd' = speaker1RoutesToAdd \ {p}
     )
  \/ (initPc = "AddSpeaker1Routes" /\ speaker1RoutesToAdd = {} /\ initPc' = "AddSpeaker2Routes" /\ UnchangedRouteVars /\ UNCHANGED vars)
  \/ (initPc = "AddSpeaker2Routes" /\ UNCHANGED <<initPc, speaker1RoutesToAdd>> /\ speaker2RoutesToAdd /= {} /\ 
      LET p == Guess(speaker2RoutesToAdd) IN
      /\ SpeakerAddLocalPrefix(2, p)
      /\ speaker2RoutesToAdd' = speaker2RoutesToAdd \ {p}
     )
  \/ (initPc = "AddSpeaker2Routes" /\ speaker2RoutesToAdd = {} /\ initPc' = "FinishedAddingRoutes" /\ UnchangedRouteVars /\ UNCHANGED vars)
  \/ (initPc = "FinishedAddingRoutes" /\ initPc' = "Run" /\ UnchangedRouteVars /\ UNCHANGED vars)
  \* FIXME: despite strong fairness enabled, not sure why many SpeakerAdvertise actions don't trigger
  (* 
  \/ (initPc = "Step3" /\ initPc' = "Step4" /\ SpeakerAdvertiseRoute(1))
  \/ (initPc = "Step6" /\ initPc' = "Step7" /\ (\E s \in {1}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step7" /\ initPc' = "Step8" /\ (\E s \in {1}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step8" /\ initPc' = "Step9" /\ (\E s \in {1}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step9" /\ initPc' = "Step10" /\ (\E s \in {2}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step10" /\ initPc' = "Run" /\ (\E s \in {2}: SpeakerAdvertiseRoute(s)))
  *)

Next ==
  \* Hacky way to force some specific actions to take place on start
  \/ InitActions
  \/ (\E self \in Speakers: Speaker(self) /\ initPc = "Run" /\ UNCHANGED simVars)
  \* EW: force a deadlock to happen instead of generic "stuttering"?
  \/ Terminating

Spec ==
  /\ Init
  /\ [][Next]_vars
  \* Simulation: if init is still happening, it should
  /\ SF_initPc(InitActions)
  /\ SimulationFairness(Speakers)

\* Termination == <>(\A self \in ProcSet: pc[self] = "Done")

=============================================================================
