package tlagraph.tlc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import tla2sany.semantic.ASTConstants;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.LetInNode;
import tla2sany.semantic.ModuleNode;
import tla2sany.semantic.NumeralNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.StringNode;
import tla2sany.semantic.SymbolNode;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;
import tlc2.value.IValue;
import tlc2.value.impl.BoolValue;
import tlc2.value.impl.IntValue;
import tlc2.value.impl.RecordValue;
import tlc2.value.impl.StringValue;
import tlc2.value.impl.Value;

/**
 * A filter on the elements of a set variable, of the one form {@code m.f1 = c1 /\ ... /\ m.fk = ck} with
 * {@code m} the bound identifier and every {@code ci} a string, a number or a Boolean written in the text.
 *
 * <p>Such a filter uses nothing but its element: no variable, no constant, no definition, no value of the
 * context. So whether an element passes is a fixed function of the filter and the element ({@link #admits}),
 * the same at every state, at every call and in every order of calls.
 *
 * <p>What it is for: in {@code \E m \in S : G /\ R} and {@code {m \in S : G /\ R}} an element on which
 * {@code G} is FALSE contributes nothing, whatever the state, and in {@code \A m \in S : G => R} it contributes
 * TRUE. So what enumerating {@code S} contributes is determined by the elements that {@code G} admits; reads of
 * {@code S} inside the rest of the body are further dependencies.
 * {@link #certify} finds {@code G} in the text; nothing here uses it for an exploration.
 */
public final class FieldFilter {
  /** The constructs a filter is looked for in. */
  public enum Construct { EXISTS, FORALL, SET }

  /** Kind of a constant: a string. */
  private static final byte STRING = 0;
  /** Kind of a constant: an integer. */
  private static final byte NUMBER = 1;
  /** Kind of a constant: a Boolean. */
  private static final byte BOOLEAN = 2;

  /** One test {@code m.field = constant} of a filter. */
  private static final class Test {
    /** The name of the field selected from the element. */
    final String field;
    /** The kind of the constant: {@link #STRING}, {@link #NUMBER} or {@link #BOOLEAN}. */
    final byte kind;
    /** The constant if it is a string, else null. */
    final String text;
    /** The constant if it is a number, else 0. */
    final int number;
    /** The constant if it is a Boolean, else false. */
    final boolean truth;

    /**
     * @param field the name of the field
     * @param kind the kind of the constant
     * @param text the constant if it is a string
     * @param number the constant if it is a number
     * @param truth the constant if it is a Boolean
     */
    Test(String field, byte kind, String text, int number, boolean truth) {
      this.field = field;
      this.kind = kind;
      this.text = text;
      this.number = number;
      this.truth = truth;
    }

    /** The test as text; a string constant in its canonical quoted form, so that the text is unambiguous. */
    String show() {
      return field + " = " + (kind == STRING ? Canon.text(new StringValue(text))
          : kind == NUMBER ? String.valueOf(number) : truth ? "TRUE" : "FALSE");
    }
  }

  /** The name of the set variable whose elements the filter is applied to. */
  private final String set;
  /** The tests, in the order in which TLC evaluates them; never empty. */
  private final List<Test> tests;

  /**
   * @param set the name of the set variable
   * @param tests the tests, in the order of evaluation
   */
  private FieldFilter(String set, List<Test> tests) {
    this.set = set;
    this.tests = Collections.unmodifiableList(tests);
  }

  /**
   * A filter given by hand: field names and constants in turn (a String, an Integer or a Boolean each).
   */
  public static FieldFilter of(String set, Object... fieldsAndConstants) {
    List<Test> tests = new ArrayList<>();
    for (int i = 0; i + 1 < fieldsAndConstants.length; i += 2) {
      String field = (String) fieldsAndConstants[i];
      Object c = fieldsAndConstants[i + 1];
      if (c instanceof String) {
        tests.add(new Test(field, STRING, (String) c, 0, false));
      } else if (c instanceof Integer) {
        tests.add(new Test(field, NUMBER, null, (Integer) c, false));
      } else if (c instanceof Boolean) {
        tests.add(new Test(field, BOOLEAN, null, 0, (Boolean) c));
      } else {
        throw new IllegalArgumentException("a constant of a filter is a string, a number or a Boolean");
      }
    }
    if (tests.isEmpty() || fieldsAndConstants.length % 2 != 0) {
      throw new IllegalArgumentException("a filter has at least one test");
    }
    return new FieldFilter(set, tests);
  }

  /**
   * The identity of the filter as a text: the set variable and, in the order of the text, every field with the
   * kind and the value of its constant, each name and each string written with quotes and escapes. Two
   * filters have the same key only if they have the same variable and the same tests; such filters admit the
   * same elements.
   */
  public String key() {
    StringBuilder sb = new StringBuilder(quoted(set)).append(" where ");
    for (int i = 0; i < tests.size(); i++) {
      Test t = tests.get(i);
      sb.append(i == 0 ? "" : " and ").append(quoted(t.field)).append(" = ")
          .append(t.kind == STRING ? quoted(t.text) : t.kind == NUMBER ? String.valueOf(t.number)
              : t.truth ? "TRUE" : "FALSE");
    }
    return sb.toString();
  }

  /** The text of {@code s} as a string constant, with its quotes and with quotes and backslashes escaped. */
  private static String quoted(String s) {
    return Canon.text(new StringValue(s));
  }

  /** The filter as one reads it; not an identity (see {@link #key}). */
  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder(set).append(" where ");
    for (int i = 0; i < tests.size(); i++) {
      sb.append(i == 0 ? "" : " and ").append(tests.get(i).show());
    }
    return sb.toString();
  }

  /** Two filters are equal if they have the same set variable and the same tests in the same order. */
  @Override
  public boolean equals(Object o) {
    return o instanceof FieldFilter && key().equals(((FieldFilter) o).key());
  }

  /** A hash code consistent with {@link #equals}: that of the key. */
  @Override
  public int hashCode() {
    return key().hashCode();
  }

  /**
   * Whether the element is in the family of the filter. The answer is false only if TLC's evaluation of the
   * filter on this element gives FALSE: the tests are taken in order, and a field whose value has the kind of
   * its constant and differs from it gives FALSE. In every other case the answer is true: all tests hold, or
   * the element is no record, a field is missing, or a value has another kind (where TLC stops with an error
   * or gives an answer this class does not reproduce). A field holding an untyped model value can compare FALSE
   * with a string or a number, and a typed model value can raise an error; both are admitted on purpose. So the
   * family can have more elements than the filter is true on, never fewer.
   */
  public boolean admits(IValue element) {
    RecordValue r;
    try {
      Value rcd = ((Value) element).toRcd();
      if (!(rcd instanceof RecordValue)) {
        return true;
      }
      r = (RecordValue) rcd;
    } catch (tlc2.tool.EvalException | util.Assert.TLCRuntimeException e) {
      return true; // TLC cannot make a record of the element: the filter fails on it
    } catch (tlc2.tool.FingerprintException e) {
      // TLC wraps an evaluation error that has a place in the text; any other cause is not an answer.
      Throwable root = e.getRootCause();
      if (root instanceof tlc2.tool.EvalException || root instanceof util.Assert.TLCRuntimeException) {
        return true;
      }
      throw e;
    }
    for (Test t : tests) {
      Value v = null;
      for (int i = 0; i < r.names.length; i++) {
        if (r.names[i].toString().equals(t.field)) {
          v = r.values[i];
        }
      }
      if (v == null) {
        return true;
      }
      if (t.kind == STRING) {
        if (!(v instanceof StringValue)) {
          return true;
        }
        if (!((StringValue) v).val.toString().equals(t.text)) {
          return false;
        }
      } else if (t.kind == NUMBER) {
        if (!(v instanceof IntValue)) {
          return true;
        }
        if (((IntValue) v).val != t.number) {
          return false;
        }
      } else {
        if (!(v instanceof BoolValue)) {
          return true;
        }
        if (((BoolValue) v).val != t.truth) {
          return false;
        }
      }
    }
    return true;
  }

  /**
   * The filter of a construct over the set variable {@code set}, or null if it has none of the admitted form.
   *
   * @param construct what the body is the body of
   * @param body the body: for EXISTS and SET the filter is its longest beginning of conjuncts of the form
   *     {@code m.f = c}; for FORALL the body must be an implication whose whole antecedent is such conjuncts
   * @param binder the bound identifier, by identity
   */
  public static FieldFilter certify(String set, Construct construct, SemanticNode body, SymbolNode binder) {
    List<Test> tests = new ArrayList<>();
    if (construct == Construct.FORALL) {
      if (!(body instanceof OpApplNode) || opcode((OpApplNode) body) != ToolGlobals.OPCODE_implies) {
        return null;
      }
      List<SemanticNode> conjuncts = new ArrayList<>();
      flatten((SemanticNode) ((OpApplNode) body).getArgs()[0], conjuncts);
      for (SemanticNode c : conjuncts) {
        Test t = atom(c, binder);
        if (t == null) {
          return null;
        }
        tests.add(t);
      }
    } else {
      List<SemanticNode> conjuncts = new ArrayList<>();
      flatten(body, conjuncts);
      for (SemanticNode c : conjuncts) {
        Test t = atom(c, binder);
        if (t == null) {
          break;
        }
        tests.add(t);
      }
    }
    return tests.isEmpty() ? null : new FieldFilter(set, tests);
  }

  /** TLC's code of the built-in operator applied by {@code a}, or -1 if the operator is not built in. */
  private static int opcode(OpApplNode a) {
    SymbolNode op = a.getOperator();
    return op.getKind() == ASTConstants.BuiltInKind ? BuiltInOPs.getOpCode(op.getName()) : -1;
  }

  /** The conjuncts of a conjunction, in the order TLC evaluates them. */
  private static void flatten(SemanticNode e, List<SemanticNode> out) {
    if (e instanceof OpApplNode) {
      int op = opcode((OpApplNode) e);
      if (op == ToolGlobals.OPCODE_cl || op == ToolGlobals.OPCODE_land) {
        for (ExprOrOpArgNode arg : ((OpApplNode) e).getArgs()) {
          if (!(arg instanceof SemanticNode)) {
            out.add(e);
            return;
          }
        }
        for (ExprOrOpArgNode arg : ((OpApplNode) e).getArgs()) {
          flatten((SemanticNode) arg, out);
        }
        return;
      }
    }
    out.add(e);
  }

  /** The test {@code m.f = c} that {@code e} is, or null. */
  private static Test atom(SemanticNode e, SymbolNode binder) {
    if (!(e instanceof OpApplNode) || opcode((OpApplNode) e) != ToolGlobals.OPCODE_eq) {
      return null;
    }
    ExprOrOpArgNode[] args = ((OpApplNode) e).getArgs();
    if (args.length != 2 || !(args[0] instanceof OpApplNode)) {
      return null;
    }
    OpApplNode select = (OpApplNode) args[0];
    if (opcode(select) != ToolGlobals.OPCODE_rs || select.getArgs().length != 2
        || !(select.getArgs()[0] instanceof OpApplNode) || !(select.getArgs()[1] instanceof StringNode)) {
      return null;
    }
    OpApplNode who = (OpApplNode) select.getArgs()[0];
    if (who.getOperator() != binder || who.getArgs().length != 0) {
      return null;
    }
    String field = ((StringNode) select.getArgs()[1]).getRep().toString();
    ExprOrOpArgNode c = args[1];
    if (c instanceof StringNode) {
      return new Test(field, STRING, ((StringNode) c).getRep().toString(), 0, false);
    }
    if (c instanceof NumeralNode) {
      NumeralNode n = (NumeralNode) c;
      return n.bigVal() != null ? null : new Test(field, NUMBER, null, n.val(), false);
    }
    if (c instanceof OpApplNode && ((OpApplNode) c).getArgs().length == 0
        && ((OpApplNode) c).getOperator().getKind() == ASTConstants.BuiltInKind) {
      String name = ((OpApplNode) c).getOperator().getName().toString();
      if (name.equals("TRUE") || name.equals("FALSE")) {
        return new Test(field, BOOLEAN, null, 0, name.equals("TRUE"));
      }
    }
    return null;
  }

  /**
   * For every quantifier and set constructor of the module with one bound identifier over a declared
   * variable: its place, its kind, the variable, and the filter found or "whole". For inspection and tests.
   */
  public static List<String> report(ModuleNode module) {
    List<String> out = new ArrayList<>();
    for (OpDefNode d : module.getOpDefs()) {
      if (d.getBody() != null && d.getOriginallyDefinedInModuleNode() == module) {
        walk(d.getBody(), out);
      }
    }
    return out;
  }

  /** Adds to {@code out} a line for every construct in {@code n} that {@link #report} describes. */
  private static void walk(SemanticNode n, List<String> out) {
    if (n == null) {
      return;
    }
    if (n instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) n;
      int op = opcode(a);
      Construct k = op == ToolGlobals.OPCODE_be ? Construct.EXISTS : op == ToolGlobals.OPCODE_bf ? Construct.FORALL
          : op == ToolGlobals.OPCODE_sso ? Construct.SET : null;
      if (k != null && a.getBdedQuantSymbolLists() != null && a.getBdedQuantSymbolLists().length == 1
          && a.getBdedQuantSymbolLists()[0].length == 1 && !a.isBdedQuantATuple()[0]
          && a.getBdedQuantBounds()[0] instanceof OpApplNode) {
        OpApplNode bound = (OpApplNode) a.getBdedQuantBounds()[0];
        SymbolNode s = bound.getOperator();
        if (bound.getArgs().length == 0 && s instanceof OpDeclNode
            && ((OpDeclNode) s).getKind() == ASTConstants.VariableDeclKind) {
          FieldFilter f = certify(s.getName().toString(), k, (SemanticNode) a.getArgs()[0],
              a.getBdedQuantSymbolLists()[0][0]);
          out.add(a.getLocation().beginLine() + ":" + a.getLocation().beginColumn() + " " + k + " "
              + (f == null ? s.getName() + " whole" : f.key()));
        }
      }
    }
    if (n instanceof LetInNode) {
      for (OpDefNode d : ((LetInNode) n).getLets()) {
        walk(d.getBody(), out);
      }
      walk(((LetInNode) n).getBody(), out);
      return;
    }
    SemanticNode[] children = n.getChildren();
    if (children != null) {
      for (SemanticNode c : children) {
        walk(c, out);
      }
    }
  }
}
