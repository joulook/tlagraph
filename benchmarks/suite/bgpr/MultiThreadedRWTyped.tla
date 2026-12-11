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

\* apalache-mc check --debug MultiThreadedRWTyped.tla

------------------------------- MODULE MultiThreadedRWTyped -------------------------------
EXTENDS Integers, Sequences, FiniteSets, TLC

Readers == {1,2}
\* Writers == {11,12,13}
Writers == {11,12}

HOWMANY == 2

(* --algorithm myalg

variables
  queue = <<>>;
  queueLocked = FALSE;
  total = 0;

define

TypeInvariant ==
  (queue \in Seq(Int)) /\
  (queueLocked \in BOOLEAN) /\
  (total \in Int)

AllWritersDone ==
    \A t \in Writers: pc[t] = "Done"

\* Each writer writes HOWMANY
Correct == (AllWritersDone /\ queue = <<>>) => total = Cardinality(Writers) * HOWMANY

CorrectTemporal == <>[](total = Cardinality(Writers) * HOWMANY)

TotalIncreases == [][total' > total]_total

end define;

\* strong fairness
fair+ process writer \in Writers
  variables tmp = <<>>, count = HOWMANY;
begin
  WriterGetLock:
(*
    if queueLocked = TRUE then
      goto WriterGetLock;
    else
      queueLocked := TRUE;
    end if;
*)
  await queueLocked = FALSE;
  queueLocked := TRUE;
  WriterGet: tmp := queue;
  WriterPut:
    either
      queue := Append(queue, 1);
    or
      queue := Append(Append(queue, 0), 1);
    end either;
    count := count - 1;
  WriterReleaseLock:
    assert queueLocked = TRUE;
    queueLocked := FALSE;
  if count > 0 then
    goto WriterGetLock;
  end if;
end process;

\* strong fairness
fair+ process reader \in Readers
  variables tmpTotal = 0, tmpQueue = <<>>;
begin
    ReaderGetLock:
      if queueLocked = TRUE then
        goto ReaderGetLock;
      else
        queueLocked := TRUE;
      end if;
    ReaderRead:
      tmpTotal := total;
      tmpQueue := queue;
    ReaderWrite:
      if Len(tmpQueue) > 0 then
        total := total + Head(tmpQueue);
        queue := Tail(tmpQueue);
      end if;
    ReaderReleaseLock:
      assert queueLocked = TRUE;
      queueLocked := FALSE;
    ReaderEnd: goto ReaderGetLock;
end process;

end algorithm; *)
\* BEGIN TRANSLATION (chksum(pcal) = "47081d94" /\ chksum(tla) = "104af307")
VARIABLES
  \* @type: Seq(Int);
  queue,
  \* @type: Bool;
  queueLocked,
  \* @type: Int;
  total,
  \* @type: Int -> Str;
  pc

(* define statement *)
TypeInvariant ==
  (queue \in Seq(Int)) /\
  (queueLocked \in BOOLEAN) /\
  (total \in Int)

AllWritersDone ==
    \A t \in Writers: pc[t] = "Done"


Correct == (AllWritersDone /\ queue = <<>>) => total = Cardinality(Writers) * HOWMANY

CorrectTemporal == <>[](total = Cardinality(Writers) * HOWMANY)

TotalIncreases == [][total' > total]_total

VARIABLES
  \* @type: Int -> Seq(Int);
  tmp,
  \* @type: Int -> Int;
  count,
  \* @type: Int -> Int;
  tmpTotal,
  \* @type: Int -> Seq(Int);
  tmpQueue

vars == << queue, queueLocked, total, pc, tmp, count, tmpTotal, tmpQueue >>

ProcSet == (Writers) \cup (Readers)

Init == (* Global variables *)
        /\ queue = <<>>
        /\ queueLocked = FALSE
        /\ total = 0
        (* Process writer *)
        /\ tmp = [self \in Writers |-> <<>>]
        /\ count = [self \in Writers |-> HOWMANY]
        (* Process reader *)
        /\ tmpTotal = [self \in Readers |-> 0]
        /\ tmpQueue = [self \in Readers |-> <<>>]
        /\ pc = [self \in ProcSet |-> CASE self \in Writers -> "WriterGetLock"
                                        [] self \in Readers -> "ReaderGetLock"]

WriterGetLock(self) == /\ pc[self] = "WriterGetLock"
                       /\ queueLocked = FALSE
                       /\ queueLocked' = TRUE
                       /\ pc' = [pc EXCEPT ![self] = "WriterGet"]
                       /\ UNCHANGED << queue, total, tmp, count, tmpTotal,
                                       tmpQueue >>

WriterGet(self) == /\ pc[self] = "WriterGet"
                   /\ tmp' = [tmp EXCEPT ![self] = queue]
                   /\ pc' = [pc EXCEPT ![self] = "WriterPut"]
                   /\ UNCHANGED << queue, queueLocked, total, count, tmpTotal,
                                   tmpQueue >>

WriterPut(self) == /\ pc[self] = "WriterPut"
                   /\ \/ /\ queue' = Append(queue, 1)
                      \/ /\ queue' = Append(Append(queue, 0), 1)
                   /\ count' = [count EXCEPT ![self] = count[self] - 1]
                   /\ pc' = [pc EXCEPT ![self] = "WriterReleaseLock"]
                   /\ UNCHANGED << queueLocked, total, tmp, tmpTotal, tmpQueue >>

WriterReleaseLock(self) == /\ pc[self] = "WriterReleaseLock"
                           /\ Assert(queueLocked = TRUE,
                                     "Failure of assertion at line 59, column 5.")
                           /\ queueLocked' = FALSE
                           /\ IF count[self] > 0
                                 THEN /\ pc' = [pc EXCEPT ![self] = "WriterGetLock"]
                                 ELSE /\ pc' = [pc EXCEPT ![self] = "Done"]
                           /\ UNCHANGED << queue, total, tmp, count, tmpTotal,
                                           tmpQueue >>

writer(self) == WriterGetLock(self) \/ WriterGet(self) \/ WriterPut(self)
                   \/ WriterReleaseLock(self)

ReaderGetLock(self) == /\ pc[self] = "ReaderGetLock"
                       /\ IF queueLocked = TRUE
                             THEN /\ pc' = [pc EXCEPT ![self] = "ReaderGetLock"]
                                  /\ UNCHANGED queueLocked
                             ELSE /\ queueLocked' = TRUE
                                  /\ pc' = [pc EXCEPT ![self] = "ReaderRead"]
                       /\ UNCHANGED << queue, total, tmp, count, tmpTotal,
                                       tmpQueue >>

ReaderRead(self) == /\ pc[self] = "ReaderRead"
                    /\ tmpTotal' = [tmpTotal EXCEPT ![self] = total]
                    /\ tmpQueue' = [tmpQueue EXCEPT ![self] = queue]
                    /\ pc' = [pc EXCEPT ![self] = "ReaderWrite"]
                    /\ UNCHANGED << queue, queueLocked, total, tmp, count >>

ReaderWrite(self) == /\ pc[self] = "ReaderWrite"
                     /\ IF Len(tmpQueue[self]) > 0
                           THEN /\ total' = total + Head(tmpQueue[self])
                                /\ queue' = Tail(tmpQueue[self])
                           ELSE /\ TRUE
                                /\ UNCHANGED << queue, total >>
                     /\ pc' = [pc EXCEPT ![self] = "ReaderReleaseLock"]
                     /\ UNCHANGED << queueLocked, tmp, count, tmpTotal,
                                     tmpQueue >>

ReaderReleaseLock(self) == /\ pc[self] = "ReaderReleaseLock"
                           /\ Assert(queueLocked = TRUE,
                                     "Failure of assertion at line 85, column 7.")
                           /\ queueLocked' = FALSE
                           /\ pc' = [pc EXCEPT ![self] = "ReaderEnd"]
                           /\ UNCHANGED << queue, total, tmp, count, tmpTotal,
                                           tmpQueue >>

ReaderEnd(self) == /\ pc[self] = "ReaderEnd"
                   /\ pc' = [pc EXCEPT ![self] = "ReaderGetLock"]
                   /\ UNCHANGED << queue, queueLocked, total, tmp, count,
                                   tmpTotal, tmpQueue >>

reader(self) == ReaderGetLock(self) \/ ReaderRead(self)
                   \/ ReaderWrite(self) \/ ReaderReleaseLock(self)
                   \/ ReaderEnd(self)

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == /\ \A self \in ProcSet: pc[self] = "Done"
               /\ UNCHANGED vars

Next == (\E self \in Writers: writer(self))
           \/ (\E self \in Readers: reader(self))
           \/ Terminating

Spec == /\ Init /\ [][Next]_vars
        /\ \A self \in Writers : SF_vars(writer(self))
        /\ \A self \in Readers : SF_vars(reader(self))

Termination == <>(\A self \in ProcSet: pc[self] = "Done")

\* END TRANSLATION

=============================================================================
\* Modification History
\* Last modified Mon Jun 23 13:41:47 EDT 2025 by edwardw
\* Created Mon Jun 09 20:47:09 EDT 2025 by edwardw
