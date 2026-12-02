package tlc2.tool.impl;

import java.util.HashMap;
import tla2sany.semantic.AtNode;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.ASTConstants;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.SymbolNode;
import tla2sany.semantic.SemanticNode;
import tlc2.tool.Action;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.EvalControl;
import tlc2.tool.IActionItemList;
import tlc2.tool.INextStateFunctor;
import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlagraph.tlc.Canon;
import tlagraph.tlc.FieldFilter;
import tlagraph.tlc.FineWrite;
import tlagraph.tlc.RecState;
import tlagraph.tlc.Recorder;
import tlc2.util.Context;
import tlc2.value.impl.FcnRcdValue;
import tlc2.value.impl.IntValue;
import tlc2.value.impl.TupleValue;
import tlc2.value.impl.Value;
import tlc2.value.impl.ValueExcept;
import util.FilenameToStream;

/**
 * (In TLC's package because the continuation type of its evaluator, {@code ActionItemList}, is not public.)
 *
 * <p>TLC's tool with a recorder. It is TLC's {@code FastTool} with these additions: while TLC treats an
 * {@code UNCHANGED} expression, the recorder is told; whatever that treatment evaluates or continues with is
 * again outside. An assignment {@code v' = v} is treated as {@code UNCHANGED v}. With cells finer than
 * variables, some reads and assignments are recorded point by point or element by element, and, with
 * witnesses, an existential over a set variable is followed one witness per evaluation. The successor states
 * TLC computes are not changed; with witnesses they are spread over several evaluations.
 */
public final class RecordingTool extends Tool {
  /**
   * The recorder. It is null while TLC's constructor runs: TLC evaluates the constant definitions of the
   * specification there, through the methods overridden below, before the fields of this class exist.
   */
  public final Recorder recorder;

  /**
   * Loads a specification as TLC does.
   *
   * @param specDir the directory of the specification
   * @param specFile the name of the root module, without extension
   * @param configFile the name of the configuration, without extension
   * @param resolver how TLC finds the files of modules
   */
  public RecordingTool(String specDir, String specFile, String configFile, FilenameToStream resolver) {
    super(specDir, specFile, configFile, resolver, new HashMap<>());
    this.recorder = new Recorder();
    RecState.install(recorder);
  }

  /**
   * Evaluates the action {@code pred} as TLC does, with the recorder told that no {@code UNCHANGED} is being treated;
   * the previous setting is restored afterwards.
   */
  @Override
  protected TLCState getNextStates(Action action, SemanticNode pred, ActionItemList acts, Context c,
      TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return getNextStatesImpl(action, pred, acts, c, s0, s1, nss, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = false;
    try {
      return getNextStatesImpl(action, pred, acts, c, s0, s1, nss, cm);
    } finally {
      rec.inFrame = old;
    }
  }

  /**
   * Evaluates an application in an action as TLC does, outside the treatment of {@code UNCHANGED}, with four
   * additions while an action is recorded: an existential over a set variable is followed witness by witness (if
   * witnesses are on); with filters on, a guarded universal quantifier over a set variable, and without
   * witnesses also an existential, whose condition has a filter ({@link FieldFilter}) reads the set through that
   * filter; {@code v' = v} is treated as {@code UNCHANGED v}; and an assignment of a form described at
   * {@link #armFineWrite} is taken as a finer write for the duration of its evaluation.
   */
  @Override
  protected TLCState getNextStatesAppl(Action action, OpApplNode pred, ActionItemList acts, Context c,
      TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return getNextStatesApplImpl(action, pred, acts, c, s0, s1, nss, cm);
    }
    if (rec.witnesses && rec.shape != null && rec.active && s0 instanceof RecState
        && ((RecState) s0).isCurrentFor(rec)) {
      int loc = witnessed(pred, c, rec);
      if (loc >= 0) {
        return followWitness(rec, loc, action, pred, acts, c, s0, s1, nss, cm);
      }
    }
    int quantifier = BuiltInOPs.getOpCode(pred.getOperator().getName());
    if (rec.filters && rec.shape != null && rec.active && s0 instanceof RecState
        && ((RecState) s0).isCurrentFor(rec)
        && (quantifier == OPCODE_bf || quantifier == OPCODE_be && !rec.witnesses)) {
      // \A m \in S : G => R and \E m \in S : G /\ R as a conjunct of an action, with S a set variable written
      // directly and G a filter. TLC evaluates the bound first. For the universal quantifier it then takes the
      // body for every element as a further conjunct, which is TRUE whatever the state for an element on which
      // G is FALSE. For the existential it produces the successors of the body for one element after the other,
      // and an element on which G is FALSE has none and reads nothing. So the set is read through the filter.
      // The successors are produced inside the call, so the read is recorded when the bound is looked up, before
      // the first of them. With witnesses on, an existential is followed witness by witness above instead.
      int loc = boundSetVariable(pred, c, rec);
      FieldFilter filter = loc < 0 ? null : FieldFilter.certify(RecState.varName(loc),
          quantifier == OPCODE_bf ? FieldFilter.Construct.FORALL : FieldFilter.Construct.EXISTS,
          (SemanticNode) pred.getArgs()[0], pred.getBdedQuantSymbolLists()[0][0]);
      if (filter != null) {
        int oldSuppress = rec.suppress;
        boolean oldConsumed = rec.consumed;
        FieldFilter oldPending = rec.pendingFilter;
        int oldPendingLoc = rec.pendingFilterLoc;
        boolean oldFrame = rec.inFrame;
        rec.inFrame = false;
        rec.suppress = loc;
        rec.consumed = false;
        rec.pendingFilter = filter;
        rec.pendingFilterLoc = loc;
        try {
          return getNextStatesApplImpl(action, pred, acts, c, s0, s1, nss, cm);
        } finally {
          rec.suppress = oldSuppress;
          rec.consumed = oldConsumed;
          rec.pendingFilter = oldPending;
          rec.pendingFilterLoc = oldPendingLoc;
          rec.inFrame = oldFrame;
        }
      }
    }
    if (rec.active && isSelfAssignment(pred, c)) {
      // v' = v with the variable written directly on both sides says what UNCHANGED v says, and TLC treats the
      // two alike (bind the value of v, or compare with the value v' already has): a frame, not a read and a
      // write.
      return processUnchanged(action, (SemanticNode) pred.getArgs()[1], acts, c, s0, s1, nss, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = false;
    int oldSuppress = rec.suppress;
    boolean armed = false;
    try {
      if (rec.shape != null && rec.active && s0 instanceof RecState && ((RecState) s0).isCurrentFor(rec)) {
        armed = armFineWrite(rec, pred, c, s0, s1, cm);
      }
      return getNextStatesApplImpl(action, pred, acts, c, s0, s1, nss, cm);
    } finally {
      if (armed) {
        rec.pending = null;
        rec.pendingLoc = -1;
        rec.suppress = oldSuppress;
      }
      rec.inFrame = old;
    }
  }

  /**
   * If {@code pred} is {@code \E x \in S : ...} with one bound identifier and {@code S} a set variable written
   * directly, the location of {@code S}; else -1.
   */
  private int witnessed(OpApplNode pred, Context c, Recorder rec) {
    if (BuiltInOPs.getOpCode(pred.getOperator().getName()) != OPCODE_be) {
      return -1;
    }
    return boundSetVariable(pred, c, rec);
  }

  /**
   * For a bounded quantifier or a set constructor {@code pred}: if it has one bound identifier that is no tuple
   * and its bound is a set variable written directly, the location of that variable; else -1.
   */
  private int boundSetVariable(OpApplNode pred, Context c, Recorder rec) {
    tla2sany.semantic.FormalParamNode[][] formals = pred.getBdedQuantSymbolLists();
    if (formals == null || formals.length != 1 || formals[0].length != 1 || pred.isBdedQuantATuple()[0]) {
      return -1;
    }
    int loc = variable(pred.getBdedQuantBounds()[0], c);
    return loc >= 0 && rec.shape[loc] == Recorder.SET ? loc : -1;
  }

  /**
   * An existential over a set variable in an action, followed witness by witness. A successor found with the
   * witness {@code e} depends on the presence of {@code e} and on what the body reads with {@code x = e}, not on
   * the other elements of the set. So that every successor has the reads of its own witnesses only, one
   * evaluation of the action follows one choice of witnesses: at this existential it tries the element it was
   * told to follow, or, if it was told nothing for this depth, it tries none and reports the elements, each
   * to be followed by an evaluation of its own. The set is looked up without being read as a whole.
   */
  private TLCState followWitness(Recorder rec, int loc, Action action, OpApplNode pred, ActionItemList acts,
      Context c, TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) {
    int depth = rec.witnessDepth;
    if (depth < rec.follow.size() && rec.follow.get(depth).node != pred) {
      return s1; // the successors through this existential belong to other evaluations
    }
    int oldSuppress = rec.suppress;
    boolean oldConsumed = rec.consumed;
    boolean oldFrame = rec.inFrame;
    Value set;
    rec.suppress = loc;
    rec.inFrame = false;
    try {
      set = this.eval(pred.getBdedQuantBounds()[0], c, s0, s1, EvalControl.Clear, cm);
    } finally {
      rec.suppress = oldSuppress;
      rec.consumed = oldConsumed;
      rec.inFrame = oldFrame;
    }
    tlc2.value.impl.ValueEnumeration elements = ((tlc2.value.impl.Enumerable) set).elements();
    // The existential is named by its place in the text: two existentials with the same identifier over the
    // same set are different choices, and their witnesses different tokens.
    tla2sany.st.Location at = pred.getLocation();
    String name = pred.getBdedQuantSymbolLists()[0][0].getName() + "@" + at.source() + ":" + at.beginLine() + ":"
        + at.beginColumn();
    if (depth == rec.follow.size()) {
      Value e;
      while ((e = elements.nextElement()) != null) {
        java.util.List<Recorder.Witness> more = new java.util.ArrayList<>(rec.follow);
        more.add(new Recorder.Witness(pred, loc, name, Canon.text(e)));
        rec.found.add(more);
      }
      return s1;
    }
    Recorder.Witness w = rec.follow.get(depth);
    Value e;
    while ((e = elements.nextElement()) != null) {
      if (Canon.text(e).equals(w.key)) {
        rec.point(loc, w.key);
        rec.witnessDepth = depth + 1;
        try {
          return this.getNextStates(action, (SemanticNode) pred.getArgs()[0], acts,
              c.cons(pred.getBdedQuantSymbolLists()[0][0], e), s0, s1, nss, cm);
        } finally {
          rec.witnessDepth = depth;
        }
      }
    }
    return s1; // the element is not in the set here
  }

  /** True if {@code pred} is {@code v' = v} for a variable {@code v} written directly on both sides. */
  private boolean isSelfAssignment(OpApplNode pred, Context c) {
    if (BuiltInOPs.getOpCode(pred.getOperator().getName()) != OPCODE_eq) {
      return false;
    }
    ExprOrOpArgNode[] args = pred.getArgs();
    if (!(args[0] instanceof SemanticNode)) {
      return false;
    }
    SymbolNode var = this.getPrimedVar((SemanticNode) args[0], c, false);
    return var != null && variable(args[1], c) == var.getName().getVarLoc();
  }

  /**
   * The location of the state variable that {@code e} is, or -1. Only the variable written directly counts,
   * not a definition, a LET or a parameter that stands for it: TLC keeps the values of those and uses them
   * again without looking the variable up, so a lookup left out of the reads for one use would be missing for
   * the others. And only a declaration that stands for itself: inside an instantiated module a declared
   * variable stands for the expression the instantiation gives it (another variable, or any expression), which
   * TLC finds in the context; such a declaration is not a variable here.
   */
  private int variable(Object e, Context c) {
    if (!(e instanceof OpApplNode)) {
      return -1;
    }
    OpApplNode a = (OpApplNode) e;
    SymbolNode op = a.getOperator();
    if (a.getArgs().length != 0 || !(op instanceof OpDeclNode)
        || ((OpDeclNode) op).getKind() != ASTConstants.VariableDeclKind) {
      return -1;
    }
    if (this.lookup(op, c, false, toolId) != op) {
      return -1;
    }
    return op.getName().getVarLoc();
  }

  /**
   * Cells finer than variables. If {@code pred} is an assignment of one of these forms to a variable that has
   * no successor value yet, prepares the recorder so that the assignment is taken as a finer write and the
   * lookup of the variable inside it is not a read of the whole variable:
   * <ul>
   *   <li>{@code f' = [f EXCEPT ![k1] = e1, ...]} for a function variable: the points {@code k1, ...} are
   *       written; a point is also read if its new value uses {@code @} or the path goes deeper;</li>
   *   <li>{@code S' = S \cup T} or {@code S' = T \cup S} for a set variable: the elements of {@code T} are
   *       added;</li>
   *   <li>{@code S' = S \ T} for a set variable: the elements of {@code T} are removed.</li>
   * </ul>
   * Returns true if it did. Whoever builds the step checks the finer write against the two values of the
   * variable and falls back to a write (and read) of the whole variable if they do not fit.
   */
  private boolean armFineWrite(Recorder rec, OpApplNode pred, Context c, TLCState s0, TLCState s1, CostModel cm) {
    if (BuiltInOPs.getOpCode(pred.getOperator().getName()) != OPCODE_eq) {
      return false;
    }
    ExprOrOpArgNode[] args = pred.getArgs();
    if (!(args[0] instanceof SemanticNode) || !(args[1] instanceof OpApplNode) || !(s1 instanceof RecState)) {
      return false;
    }
    SymbolNode var = this.getPrimedVar((SemanticNode) args[0], c, false);
    int loc = var == null ? -1 : var.getName().getVarLoc();
    if (loc < 0 || ((RecState) s1).hasValue(loc)) {
      return false;
    }
    OpApplNode rhs = (OpApplNode) args[1];
    int op = BuiltInOPs.getOpCode(rhs.getOperator().getName());
    ExprOrOpArgNode[] r = rhs.getArgs();
    FineWrite fw = new FineWrite();
    if (rec.shape[loc] == Recorder.FUNCTION && op == OPCODE_exc && variable(r[0], c) == loc) {
      for (int i = 1; i < r.length; i++) {
        OpApplNode pair = (OpApplNode) r[i];
        ExprOrOpArgNode[] path = ((OpApplNode) pair.getArgs()[0]).getArgs();
        String key = Canon.text(this.eval((SemanticNode) path[0], c, s0, s1, EvalControl.Clear, cm));
        fw.set.add(key);
        if (path.length > 1 || mentionsAt(pair.getArgs()[1])) {
          rec.point(loc, key);
        }
      }
    } else if (rec.shape[loc] == Recorder.SET && op == OPCODE_cup
        && (variable(r[0], c) == loc) != (variable(r[1], c) == loc)) {
      Object other = variable(r[0], c) == loc ? r[1] : r[0];
      java.util.SortedMap<String, Value> els = Canon.elementValues(this.eval((SemanticNode) other, c, s0, s1,
          EvalControl.Clear, cm));
      if (els == null) {
        return false;
      }
      fw.set.addAll(els.keySet());
      for (java.util.Map.Entry<String, Value> el : els.entrySet()) {
        rec.elements.putIfAbsent(el.getKey(), el.getValue());
      }
    } else if (rec.shape[loc] == Recorder.SET && op == OPCODE_setdiff && variable(r[0], c) == loc
        && variable(r[1], c) != loc) {
      java.util.SortedMap<String, Value> els = Canon.elementValues(this.eval((SemanticNode) r[1], c, s0, s1,
          EvalControl.Clear, cm));
      if (els == null) {
        return false;
      }
      fw.removed.addAll(els.keySet());
      for (java.util.Map.Entry<String, Value> el : els.entrySet()) {
        rec.elements.putIfAbsent(el.getKey(), el.getValue()); // a removed element may be in no state
      }
    } else {
      return false;
    }
    rec.pending = fw;
    rec.pendingLoc = loc;
    rec.suppress = loc;
    rec.assignedFinely.set(loc);
    return true;
  }

  /**
   * False only if {@code @} certainly does not occur in the expression: it is made of numbers, strings and
   * operators applied to such expressions. Anything else (a LAMBDA, an operator given as an argument, a LET,
   * a bound of a quantifier) may hide an {@code @} and counts as one. Saying true too often costs nothing but
   * a read of a point that the step writes anyway.
   */
  private static boolean mentionsAt(Object e) {
    if (e instanceof tla2sany.semantic.NumeralNode || e instanceof tla2sany.semantic.StringNode
        || e instanceof tla2sany.semantic.DecimalNode) {
      return false;
    }
    if (!(e instanceof OpApplNode) || e instanceof AtNode) {
      return true;
    }
    OpApplNode a = (OpApplNode) e;
    if (a.getBdedQuantBounds() != null && a.getBdedQuantBounds().length > 0) {
      return true;
    }
    if (a.getUnbdedQuantSymbols() != null && a.getUnbdedQuantSymbols().length > 0) {
      return true;
    }
    for (ExprOrOpArgNode arg : a.getArgs()) {
      if (arg == null || mentionsAt(arg)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Treats an {@code UNCHANGED} expression as TLC does, with the recorder told so: its lookups and binds are frames.
   */
  @Override
  protected TLCState processUnchanged(Action action, SemanticNode expr, ActionItemList acts, Context c,
      TLCState s0, TLCState s1, INextStateFunctor nss, CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return processUnchangedImpl(action, expr, acts, c, s0, s1, nss, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = true;
    try {
      return processUnchangedImpl(action, expr, acts, c, s0, s1, nss, cm);
    } finally {
      rec.inFrame = old;
    }
  }

  /**
   * Evaluates an expression as TLC does, outside the treatment of {@code UNCHANGED}: what an {@code UNCHANGED}
   * evaluates is recorded as reads.
   */
  @Override
  public Value eval(SemanticNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return evalImpl(expr, c, s0, s1, control, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = false;
    try {
      return evalImpl(expr, c, s0, s1, control, cm);
    } finally {
      rec.inFrame = old;
    }
  }

  /**
   * Evaluates an application as TLC does, outside the treatment of {@code UNCHANGED}. With cells finer than variables,
   * {@code f[e]}, {@code r.fld} and {@code DOMAIN f} on a function variable and {@code e \in S} and {@code e \notin S}
   * on a set variable leave the lookup of the variable out of the reads and record the point or element instead
   * ({@code DOMAIN f} records nothing). With filters on, a bounded existential, a set constructor
   * {@code {m \in S : ...}} or a bounded universal quantifier, with one bound identifier that is no tuple, over a
   * set variable written directly, whose condition has a filter ({@link FieldFilter}: leading comparisons of
   * fields with literals; for the universal quantifier, the antecedent of an implication), leaves the lookup of
   * the set by its bound out of the reads and records a read through that filter; this applies only on the
   * current state and neither inside {@code ENABLED} nor under a prime.
   */
  @Override
  protected Value evalAppl(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    if (BuiltInOPs.getOpCode(expr.getOperator().getName()) == OPCODE_exc) {
      return evalExcept(expr, c, s0, s1, control, cm);
    }
    return evalRecorded(expr, c, s0, s1, control, cm);
  }

  /**
   * Evaluates {@code [f EXCEPT ![a] = e, ...]} as TLC does, except for how an argument is looked up in a tuple.
   *
   * <p>TLC first looks every argument {@code a} up in {@code f}; if {@code f} has no value there, it leaves
   * {@code f} unchanged and prints a warning. A function that TLC holds as an explicit list of arguments and
   * values answers that an argument of another kind, such as a model value, is not in its domain. A tuple
   * rejects every argument that is no integer with an error. The values of a state hold every function on
   * {@code 1..n} as a tuple ({@link Canon#normal}), however the specification built it, so here a tuple is
   * asked as the explicit function it equals: an expression that TLC evaluates on its own form of the value is
   * evaluated to the same result.
   */
  private Value evalExcept(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    ExprOrOpArgNode[] args = expr.getArgs();
    Value result = this.eval((SemanticNode) args[0], c, s0, s1, control, cm);
    for (int i = 1; i < args.length; i++) {
      ExprOrOpArgNode[] pair = ((OpApplNode) args[i]).getArgs();
      ExprOrOpArgNode[] components = ((OpApplNode) pair[0]).getArgs();
      Value[] path = new Value[components.length];
      for (int j = 0; j < path.length; j++) {
        path[j] = this.eval((SemanticNode) components[j], c, s0, s1, control, cm);
      }
      Value at = selectPath(result, path);
      if (at != null) {
        Value rhs = this.eval((SemanticNode) pair[1], c.cons(EXCEPT_AT, at), s0, s1, control, cm);
        result = (Value) result.takeExcept(new ValueExcept(path, rhs));
      }
    }
    return result;
  }

  /**
   * The value of {@code function} at the path of arguments, or null if some argument on the way is not in the
   * domain. A tuple that is asked for an argument that is no integer answers as the function with the explicit
   * domain {@code 1..n} that it equals. Everything else is TLC's own lookup, with TLC's own errors.
   */
  private static Value selectPath(Value function, Value[] path) {
    Value current = function;
    for (Value argument : path) {
      if (current instanceof TupleValue && !(argument instanceof IntValue)) {
        Value[] elems = ((TupleValue) current).elems;
        Value[] domain = new Value[elems.length];
        for (int i = 0; i < domain.length; i++) {
          domain[i] = IntValue.gen(i + 1);
        }
        current = new FcnRcdValue(domain, elems, true).select(argument);
      } else {
        current = current.select(new Value[] {argument});
      }
      if (current == null) {
        return null;
      }
    }
    return current;
  }

  /**
   * Evaluates an application that is no EXCEPT as TLC does, with the additions that {@link #evalAppl} describes
   * while an action is recorded.
   */
  private Value evalRecorded(OpApplNode expr, Context c, TLCState s0, TLCState s1, int control, CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return evalApplImpl(expr, c, s0, s1, control, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = false;
    try {
      if (rec.shape != null && rec.active && s0 instanceof RecState && ((RecState) s0).isCurrentFor(rec)) {
        // Cells finer than variables: f[e] on a function variable reads one point; e \in S and e \notin S on a
        // set variable read the presence of one element. Exactly one lookup of the variable on the current
        // state is left out of the reads of whole variables: for f[e] it is the lookup of f, which is
        // evaluated first; for e \in S it is the lookup of S unless e looks S up itself, and then the lookup
        // of S counts as the read of the whole set that e made.
        // The same holds for r.fld on a record variable (the point is the field) and for DOMAIN f on a function
        // variable, which reads nothing: such a variable has the same domain in every state.
        int op = BuiltInOPs.getOpCode(expr.getOperator().getName());
        boolean function = op == OPCODE_fa || op == OPCODE_rs || op == OPCODE_domain;
        if (function || op == OPCODE_in || op == OPCODE_notin) {
          ExprOrOpArgNode[] args = expr.getArgs();
          int loc = variable(args[function ? 0 : 1], c);
          if (loc >= 0 && rec.shape[loc] == (function ? Recorder.FUNCTION : Recorder.SET)) {
            int oldSuppress = rec.suppress;
            boolean oldConsumed = rec.consumed;
            rec.suppress = loc;
            rec.consumed = false;
            try {
              Value result = evalApplImpl(expr, c, s0, s1, control, cm);
              if (rec.consumed && op != OPCODE_domain) {
                // The variable was looked up on the current state: only this point or element counts.
                Value key = op == OPCODE_rs ? (Value) args[1].getToolObject(toolId)
                    : this.eval((SemanticNode) args[op == OPCODE_fa ? 1 : 0], c, s0, s1, control, cm);
                String text = Canon.text(key);
                rec.point(loc, text);
                if (!function) {
                  rec.elements.putIfAbsent(text, key); // the element may be in no state
                }
              }
              return result;
            } finally {
              rec.suppress = oldSuppress;
              rec.consumed = oldConsumed;
            }
          }
        }
        FieldFilter.Construct construct = op == OPCODE_be ? FieldFilter.Construct.EXISTS
            : op == OPCODE_bf ? FieldFilter.Construct.FORALL : op == OPCODE_sso ? FieldFilter.Construct.SET : null;
        if (rec.filters && construct != null && !EvalControl.isEnabled(control) && !EvalControl.isPrimed(control)) {
          // \E m \in S : G /\ R and {m \in S : G /\ R} and \A m \in S : G => R, evaluated as expressions, with
          // S a set variable written directly and G a filter: an element on which G is FALSE contributes
          // nothing (FALSE to the existential, no element to the set, TRUE to the universal), so the set is
          // read through the filter only. TLC evaluates the bound before the body, so the lookup left out is
          // the bound's; a use of S in the body is an ordinary read of the whole set.
          int loc = boundSetVariable(expr, c, rec);
          FieldFilter filter = loc < 0 ? null : FieldFilter.certify(RecState.varName(loc),
              construct, (SemanticNode) expr.getArgs()[0], expr.getBdedQuantSymbolLists()[0][0]);
          if (filter != null) {
            int oldSuppress = rec.suppress;
            boolean oldConsumed = rec.consumed;
            rec.suppress = loc;
            rec.consumed = false;
            try {
              Value result = evalApplImpl(expr, c, s0, s1, control, cm);
              if (rec.consumed) {
                if (result instanceof tlc2.value.impl.SetPredValue) {
                  // TLC kept the constructor unevaluated: the value of the variable is no enumeration. The
                  // condition would then be evaluated later and only for some elements, outside this record.
                  throw new IllegalStateException("the set " + RecState.varName(loc)
                      + " of a state is not stored as an enumeration");
                }
                rec.filtered(loc, filter);
              }
              return result;
            } finally {
              rec.suppress = oldSuppress;
              rec.consumed = oldConsumed;
            }
          }
        }
      }
      return evalApplImpl(expr, c, s0, s1, control, cm);
    } finally {
      rec.inFrame = old;
    }
  }

  /** As TLC's {@code FastTool}: the value is returned without recording the expression it came from. */
  @Override
  protected Value setSource(SemanticNode expr, Value value) {
    return value;
  }

  /** Evaluates {@code ENABLED} as TLC does, outside the treatment of {@code UNCHANGED}. */
  @Override
  public TLCState enabled(SemanticNode pred, IActionItemList acts, Context c, TLCState s0, TLCState s1,
      CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return enabledImpl(pred, (ActionItemList) acts, c, s0, s1, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = false;
    try {
      return enabledImpl(pred, (ActionItemList) acts, c, s0, s1, cm);
    } finally {
      rec.inFrame = old;
    }
  }

  /** Evaluates an application inside {@code ENABLED} as TLC does, outside the treatment of {@code UNCHANGED}. */
  @Override
  protected TLCState enabledAppl(OpApplNode pred, ActionItemList acts, Context c, TLCState s0, TLCState s1,
      CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return enabledApplImpl(pred, acts, c, s0, s1, cm);
    }
    boolean old = rec.inFrame;
    rec.inFrame = false;
    try {
      return enabledApplImpl(pred, acts, c, s0, s1, cm);
    } finally {
      rec.inFrame = old;
    }
  }

  /**
   * Treats {@code UNCHANGED} inside {@code ENABLED} as TLC does, but records it as an evaluation, not a frame: the
   * lookups it makes are reads.
   */
  @Override
  protected TLCState enabledUnchanged(SemanticNode expr, ActionItemList acts, Context c, TLCState s0,
      TLCState s1, CostModel cm) {
    final Recorder rec = recorder;
    if (rec == null) {
      return enabledUnchangedImpl(expr, acts, c, s0, s1, cm);
    }
    // UNCHANGED v inside ENABLED: TLC evaluates v on the current state and binds it in the successor it
    // builds for the ENABLED. That successor is a state of TLC's own, whose lookups are not recorded, so a
    // later use of v' inside the ENABLED would depend on v without a trace: the evaluation of v is a read.
    boolean old = rec.inFrame;
    rec.inFrame = false;
    try {
      return enabledUnchangedImpl(expr, acts, c, s0, s1, cm);
    } finally {
      rec.inFrame = old;
    }
  }
}
