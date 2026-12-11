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
BgpGrTwoSpeakersSimple - Minimal two-speaker scenario for basic verification

This specification extends the main BgpGr specification to provide a simplified
two-speaker scenario for easier analysis and basic verification. It models two
speakers connected to each other, each with one route, making it ideal for
understanding fundamental BGP Graceful Restart behaviours.
*)

------------------------------- MODULE BgpGrTwoSpeakersSimple -------------------------------
EXTENDS Integers, Sequences, FiniteSets, TLC, Option, BgpGr

\* **********
\* Simulation variables
\* **********

\* Simulation: 2 speakers connected to each other, each with 1 route
Speakers == {1, 2}

SpeakerInvariants == \A self \in Speakers: SpeakerInvariant(self)

VARIABLES
  \* Used in the simulation to artificially run a few steps first
  \* to set up the network topology.
  \* @type: Str;
  initPc

Init ==
  /\ SpeakerInit(Speakers)
  /\ SpeakerInitIncoming(Speakers)
  /\ initPc = "Init"
  /\ lastAction = <<-1, "Init">>

RoutingInvariant == RoutingSync(Speakers)

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == \* /\ \A s \in Speakers: speakerPc[s] = "Done"
               /\ UNCHANGED vars
               /\ UNCHANGED initPc

\* Hacky way to get unique routes
ps == RoutePrefixes
p1 == Guess(ps)
p2 == Guess(ps \ {p1})

InitActions ==
  \/ (initPc = "Init" /\ initPc' = "Step1" /\ SpeakerOpen(1, 2))
  \/ (initPc = "Step1" /\ initPc' = "Step2" /\ SpeakerAddLocalPrefix(1, p1))
  \/ (initPc = "Step2" /\ initPc' = "Step3" /\ SpeakerAddLocalPrefix(2, p2))
  \/ (initPc = "Step3" /\ initPc' = "Run" /\ UNCHANGED vars)
  \* FIXME: despite strong fairness enabled, not sure why many SpeakerAdvertise actions don't trigger
  (*\/ (initPc = "Step3" /\ initPc' = "Step4" /\ SpeakerAdvertiseRoute(1))
  \/ (initPc = "Step6" /\ initPc' = "Step7" /\ (\E s \in {1}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step7" /\ initPc' = "Step8" /\ (\E s \in {1}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step8" /\ initPc' = "Step9" /\ (\E s \in {1}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step9" /\ initPc' = "Step10" /\ (\E s \in {2}: SpeakerAdvertiseRoute(s)))
  \/ (initPc = "Step10" /\ initPc' = "Run" /\ (\E s \in {2}: SpeakerAdvertiseRoute(s)))*)

Next ==
  \* Hacky way to force some specific actions to take place on start
  \/ InitActions
  \/ (\E self \in Speakers: Speaker(self) /\ UNCHANGED initPc /\ initPc = "Run")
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
