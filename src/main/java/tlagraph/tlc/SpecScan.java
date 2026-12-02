package tlagraph.tlc;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import tla2sany.semantic.AssumeNode;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.ModuleNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpArgNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.SymbolNode;
import tlc2.value.impl.EvaluatingValue;
import tlc2.value.impl.MethodValue;

/**
 * A scan of a specification for operators whose value is not a function of the variables read (TLC's
 * registers and level, random choices, the trace, input and output). A footprint cannot describe them, so a
 * specification that mentions one is refused.
 *
 * <p>An operator is judged by its source definition (the definition it is an instance of, through any
 * {@code INSTANCE}) and the module that definition is in:
 * <ul>
 *   <li>the standard modules of {@link #PURE}: allowed;</li>
 *   <li>the standard modules {@code TLC} and {@code TLCExt}: allowed only if the name is in {@link #TLC_OK} or
 *       {@link #TLCEXT_OK}; these lists were made by reading {@code TLC.tla}, {@code TLCExt.tla} and their Java
 *       classes in the TLC source at the pinned commit. {@code ToString} is not in the list: it prints a value
 *       as TLC happens to represent it, so equal values can give different strings;</li>
 *   <li>the standard modules of {@link #REFUSED_MODULES}: refused;</li>
 *   <li>any other module: refused if TLC evaluates the operator by a Java method (a module override), allowed
 *       otherwise (its body is scanned).</li>
 * </ul>
 * A module is standard if TLC loaded it from its library ({@code ModuleNode.isStandard}), not by its name: a
 * module of the user that has the name of a standard module is scanned like any other.
 * The scan is syntactic: every definition and assumption of every module is visited, used or not, and every
 * operator the configuration substitutes for another is treated as mentioned.
 *
 * <p>It is a safeguard, not a proof: it shows that no refused operator is mentioned in the ways it knows. It
 * does not look at the Java code TLC loads for an operator of a standard module, so a class on the class path
 * that replaces one is not seen. The caller must ensure that evaluation is deterministic and depends only on
 * values. {@code --footprints} tests the footprint conditions on the states found; it does not test that an
 * evaluation gives the same result when repeated.
 */
final class SpecScan {

  /** The standard modules whose operators are all functions of their arguments; their operators are allowed. */
  static final Set<String> PURE = new HashSet<>(Arrays.asList(
      "Naturals", "Integers", "Reals", "Sequences", "FiniteSets", "Bags", "TransitiveClosure"));

  /**
   * The operators of the standard module {@code TLC} that are allowed: their value depends only on their arguments, or
   * they only print or check.
   */
  static final Set<String> TLC_OK = new HashSet<>(Arrays.asList(
      "Print", "PrintT", "Assert", ":>", "@@", "Permutations", "SortSeq", "TLCEval"));

  /** The operators of the standard module {@code TLCExt} that are allowed. */
  static final Set<String> TLCEXT_OK = new HashSet<>(Arrays.asList("AssertEq", "AssertError", "TLCModelValue"));

  /**
   * The standard modules all of whose operators are refused: random choices, input and output, the trace, and operators
   * whose value depends on how TLC represents a value.
   */
  static final Set<String> REFUSED_MODULES = new HashSet<>(Arrays.asList(
      "Randomization", "Json", "_JsonTrace", "_TLCTrace", "_Possible", "IOUtils", "CSV", "Strings", "AnySet"));

  /** The number of TLC's tool, under which TLC stores how it evaluates a definition. */
  private final int toolId;
  /** The refused operators found so far, as {@code Module!Name}, sorted. */
  private final Set<String> found = new TreeSet<>();
  /** The nodes already walked, by identity, so that every node is visited once. */
  private final IdentityHashMap<SemanticNode, Boolean> seen = new IdentityHashMap<>();

  /** @param toolId the number of TLC's tool */
  private SpecScan(int toolId) {
    this.toolId = toolId;
  }

  /**
   * The refused operators the specification mentions, as {@code Module!Name}, sorted.
   *
   * @param modules the modules of the specification
   * @param root its root module
   * @param overrides the substitutions of the configuration ({@code lhs <- rhs}), with those of its modules
   * @param modOverrides the substitutions of the configuration for definitions of particular modules
   *     ({@code lhs <- [Module] rhs}), by module
   * @param toolId the number of TLC's tool, under which TLC stores how it evaluates a definition
   */
  static Set<String> refusedOperators(ModuleNode[] modules, ModuleNode root, Hashtable<String, String> overrides,
      Hashtable<?, ?> modOverrides, int toolId) {
    SpecScan scan = new SpecScan(toolId);
    for (ModuleNode m : modules) {
      if (standard(m)) {
        continue;
      }
      for (OpDefNode d : m.getOpDefs()) {
        // The definitions a module has by EXTENDS are among its own: those of the standard modules are judged
        // where they are mentioned, not by their bodies.
        if (standard(source(d).getOriginallyDefinedInModuleNode())) {
          continue;
        }
        if (d.getBody() != null) {
          scan.walk(d.getBody());
        }
      }
      for (AssumeNode a : m.getAssumptions()) {
        if (a.getAssume() != null) {
          scan.walk(a.getAssume());
        }
      }
    }
    Set<String> substituted = new HashSet<>(overrides.values());
    for (Object o : modOverrides.values()) {
      if (o instanceof Map) {
        for (Object rhs : ((Map<?, ?>) o).values()) {
          substituted.add(String.valueOf(rhs));
        }
      }
    }
    for (String rhs : substituted) {
      boolean resolved = false;
      for (ModuleNode m : modules) {
        OpDefNode d = m.getOpDef(rhs);
        if (d != null) {
          resolved = true;
          scan.check(d);
        }
      }
      if (!resolved && root.getOpDef(rhs) == null) {
        // A substituted name that is no definition of any module: a model value or a number. Nothing to judge.
        continue;
      }
    }
    return scan.found;
  }

  /** The definition {@code d} is an instance of, through any number of instantiations. */
  private static OpDefNode source(OpDefNode d) {
    OpDefNode src = d;
    for (int i = 0; i < 100 && src.getSource() != null && src.getSource() != src; i++) {
      src = src.getSource();
    }
    return src;
  }

  /** True for a module that TLC loaded from its library and that this scan knows by name. */
  private static boolean standard(ModuleNode m) {
    if (m == null || !m.isStandard()) {
      return false;
    }
    String module = m.getName().toString();
    return PURE.contains(module) || module.equals("TLC") || module.equals("TLCExt")
        || REFUSED_MODULES.contains(module);
  }

  /**
   * Judges the operator {@code op} by its source definition and the module of that definition (see the class comment)
   * and adds it to {@link #found} if it is refused. A definition of a module that is not standard has its body scanned
   * as well. A symbol that is not a definition (a variable, a constant, a bound identifier) is ignored.
   */
  private void check(SymbolNode op) {
    if (!(op instanceof OpDefNode)) {
      return;
    }
    OpDefNode d = (OpDefNode) op;
    OpDefNode src = source(d);
    ModuleNode origin = src.getOriginallyDefinedInModuleNode();
    if (origin == null) {
      // A built-in operator of TLA+, or a definition that belongs to no module: only its body can matter.
      if (d.getBody() != null) {
        walk(d.getBody());
      }
      return;
    }
    String module = origin.getName().toString();
    String name = src.getName().toString();
    if (name.contains("!")) {
      name = name.substring(name.lastIndexOf('!') + 1);
    }
    boolean refused;
    if (!standard(origin)) {
      refused = javaMethod(d) || javaMethod(src);
      // A definition that is not among those of a module (a LAMBDA, a definition of a LET) is reached only
      // here: its body is scanned too. Bodies already visited are skipped.
      if (d.getBody() != null) {
        walk(d.getBody());
      }
    } else if (PURE.contains(module)) {
      refused = false;
    } else if (module.equals("TLC")) {
      refused = !TLC_OK.contains(name);
    } else if (module.equals("TLCExt")) {
      refused = !TLCEXT_OK.contains(name);
    } else {
      refused = true;
    }
    if (refused) {
      found.add(module + "!" + name);
    }
  }

  /**
   * True if TLC evaluates the definition by a Java method. TLC stores the method on the body of the definition
   * ({@code SpecProcessor}: {@code getBody().setToolObject}); the definition itself is looked at as well.
   */
  private boolean javaMethod(OpDefNode d) {
    return isMethod(d.getToolObject(toolId)) || (d.getBody() != null && isMethod(d.getBody().getToolObject(toolId)));
  }

  /** True if {@code o} is how TLC evaluates a definition by Java code: a method value or an evaluating value. */
  private static boolean isMethod(Object o) {
    return o instanceof MethodValue || o instanceof EvaluatingValue;
  }

  /**
   * Walks the node {@code n} and its children, once per node, and judges every operator applied or passed as an
   * argument. A definition of a standard module met inside an expression is not entered.
   */
  private void walk(SemanticNode n) {
    if (n == null || seen.put(n, Boolean.TRUE) != null) {
      return;
    }
    if (n instanceof OpDefNode) {
      // A definition met inside an expression (a LET, also a LET with an INSTANCE): one of a standard module is
      // judged where it is mentioned, not by its body.
      if (standard(source((OpDefNode) n).getOriginallyDefinedInModuleNode())) {
        return;
      }
    }
    if (n instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) n;
      check(a.getOperator());
      for (ExprOrOpArgNode arg : a.getArgs()) {
        if (arg instanceof OpArgNode) {
          check(((OpArgNode) arg).getOp());
        }
      }
    } else if (n instanceof OpArgNode) {
      check(((OpArgNode) n).getOp());
    }
    SemanticNode[] children = n.getChildren();
    if (children != null) {
      for (SemanticNode c : children) {
        walk(c);
      }
    }
  }
}
