package tlagraph.tlc;

import java.util.IdentityHashMap;
import java.util.SortedSet;
import java.util.TreeSet;
import tla2sany.semantic.ASTConstants;
import tla2sany.semantic.ExprOrOpArgNode;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpArgNode;
import tla2sany.semantic.OpDeclNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.SymbolNode;
import tlc2.tool.BuiltInOPs;
import tlc2.tool.ToolGlobals;

/**
 * The variables an action can read or write, from its text: every state variable that occurs in the expression
 * of the action or in a definition reachable from it, except where it only occurs as a frame.
 *
 * <p>Reachable: through the operators applied (their definitions, also those the configuration substitutes),
 * operators passed as arguments, the definitions of a LET, and the substitutions of an instantiation. A frame:
 * the argument of {@code UNCHANGED} when it is a variable, a tuple of frames, or a defined operator without
 * arguments whose definition is a frame (as {@code vars == <<x, y>>}). Any other argument of {@code UNCHANGED}
 * is an expression that is evaluated, and its variables count.
 *
 * <p>The set is larger than what one evaluation reads and writes: it has every branch of a conditional and of
 * a disjunction. It is meant to contain the footprint of every step of the action; the caller checks that at
 * every step it takes.
 */
final class StaticFootprint {
  /** The number of TLC's tool, under which TLC stores the definitions the configuration substitutes. */
  private final int toolId;
  /** The names of the variables found so far, sorted. */
  private final SortedSet<String> variables = new TreeSet<>();
  /**
   * The nodes already walked, by identity, so that every node, and every definition reached more than once, is walked
   * only once.
   */
  private final IdentityHashMap<SemanticNode, Boolean> seen = new IdentityHashMap<>();

  /** @param toolId the number of TLC's tool */
  private StaticFootprint(int toolId) {
    this.toolId = toolId;
  }

  /** The names of the variables that occur in {@code action}, frames apart. */
  static SortedSet<String> of(SemanticNode action, int toolId) {
    StaticFootprint f = new StaticFootprint(toolId);
    f.walk(action);
    return f.variables;
  }

  /**
   * Walks the node {@code n} and its children, once per node: records the variables applied or passed, enters the
   * definitions they reach, and skips an {@code UNCHANGED} whose argument is a frame.
   */
  private void walk(SemanticNode n) {
    if (n == null || seen.put(n, Boolean.TRUE) != null) {
      return;
    }
    if (n instanceof OpApplNode) {
      OpApplNode a = (OpApplNode) n;
      SymbolNode op = a.getOperator();
      if (BuiltInOPs.getOpCode(op.getName()) == ToolGlobals.OPCODE_unchanged
          && a.getArgs().length == 1 && frame(a.getArgs()[0], 0)) {
        return;
      }
      symbol(op);
      for (ExprOrOpArgNode arg : a.getArgs()) {
        if (arg instanceof OpArgNode) {
          symbol(((OpArgNode) arg).getOp());
        }
      }
    } else if (n instanceof OpArgNode) {
      symbol(((OpArgNode) n).getOp());
    }
    SemanticNode[] children = n.getChildren();
    if (children != null) {
      for (SemanticNode c : children) {
        walk(c);
      }
    }
  }

  /** A symbol that is applied or passed: a variable is recorded, a definition is entered. */
  private void symbol(SymbolNode op) {
    if (op instanceof OpDeclNode && ((OpDeclNode) op).getKind() == ASTConstants.VariableDeclKind) {
      variables.add(op.getName().toString());
    }
    if (op instanceof OpDefNode) {
      walk(((OpDefNode) op).getBody());
    }
    // What TLC evaluates in place of the symbol: a definition the configuration substitutes for it.
    Object replaced = op.getToolObject(toolId);
    if (replaced instanceof OpDefNode) {
      walk(((OpDefNode) replaced).getBody());
    }
    if (op instanceof OpDefNode && ((OpDefNode) op).getBody() != null) {
      Object body = ((OpDefNode) op).getBody().getToolObject(toolId);
      if (body instanceof OpDefNode) {
        walk(((OpDefNode) body).getBody());
      }
    }
  }

  /** True if {@code e} is a variable, a tuple of frames, or an operator without arguments defined as a frame. */
  private boolean frame(SemanticNode e, int depth) {
    if (!(e instanceof OpApplNode) || depth > 50) {
      return false;
    }
    OpApplNode a = (OpApplNode) e;
    SymbolNode op = a.getOperator();
    if (op instanceof OpDeclNode) {
      return ((OpDeclNode) op).getKind() == ASTConstants.VariableDeclKind && a.getArgs().length == 0;
    }
    if (BuiltInOPs.getOpCode(op.getName()) == ToolGlobals.OPCODE_tup) {
      for (ExprOrOpArgNode arg : a.getArgs()) {
        if (!frame(arg, depth + 1)) {
          return false;
        }
      }
      return true;
    }
    if (op instanceof OpDefNode && a.getArgs().length == 0 && op.getToolObject(toolId) == null) {
      OpDefNode d = (OpDefNode) op;
      return d.getBody() != null && d.getBody().getToolObject(toolId) == null && frame(d.getBody(), depth + 1);
    }
    return false;
  }
}
