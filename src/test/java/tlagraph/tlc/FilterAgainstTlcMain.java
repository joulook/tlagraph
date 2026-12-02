package tlagraph.tlc;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tla2sany.semantic.OpApplNode;
import tla2sany.semantic.OpDefNode;
import tla2sany.semantic.SemanticNode;
import tla2sany.semantic.SymbolNode;
import tlc2.tool.EvalControl;
import tlc2.tool.TLCState;
import tlc2.tool.coverage.CostModel;
import tlc2.tool.impl.FastTool;
import tlc2.util.Context;
import tlc2.value.impl.BoolValue;
import tlc2.value.impl.Value;
import util.SimpleFilenameToStream;

/**
 * Compares {@link FieldFilter#admits} with TLC. The module given has definitions {@code Q...} of the form
 * {@code \E m \in S : filter} and definitions {@code E...} of elements. For every pair, TLC evaluates the filter
 * with {@code m} bound to the element: TRUE, FALSE, or an error. The filter certified from the text must admit
 * the element unless TLC says FALSE. Prints, after a line {@code filter-oracle:}, the numbers of pairs of each
 * kind and of failures. One process handles one module.
 */
public final class FilterAgainstTlcMain {
  private FilterAgainstTlcMain() {}

  /**
   * Runs the comparison on the module {@code args[0]} and exits with status 0 if no filter refuses an element
   * on which TLC does not answer FALSE and no answer changed between two calls.
   */
  public static void main(String[] args) {
    File spec = new File(args[0]);
    String dir = spec.getAbsoluteFile().getParent();
    String name = spec.getName().replace(".tla", "");
    FastTool tool = new FastTool(dir, name, name, new SimpleFilenameToStream(dir));
    Map<String, OpDefNode> filters = new TreeMap<>();
    Map<String, OpDefNode> elements = new TreeMap<>();
    for (OpDefNode d : tool.getSpecProcessor().getRootModule().getOpDefs()) {
      String n = d.getName().toString();
      if (n.startsWith("Q")) {
        filters.put(n, d);
      } else if (n.startsWith("E") && n.length() == 3) {
        elements.put(n, d);
      }
    }
    int tlcTrue = 0;
    int tlcFalse = 0;
    int tlcError = 0;
    int refused = 0;
    int unstable = 0;
    List<String> unsound = new ArrayList<>();
    List<String> imprecise = new ArrayList<>();
    for (Map.Entry<String, OpDefNode> q : filters.entrySet()) {
      OpApplNode exists = (OpApplNode) q.getValue().getBody();
      SemanticNode body = (SemanticNode) exists.getArgs()[0];
      SymbolNode binder = exists.getBdedQuantSymbolLists()[0][0];
      FieldFilter filter = FieldFilter.certify("S", FieldFilter.Construct.EXISTS, body, binder);
      if (filter == null) {
        throw new IllegalStateException(q.getKey() + " has no filter");
      }
      for (Map.Entry<String, OpDefNode> e : elements.entrySet()) {
        Value element = (Value) tool.eval(e.getValue().getBody(), Context.Empty, TLCState.Empty, TLCState.Empty,
            EvalControl.Clear, CostModel.DO_NOT_RECORD);
        boolean before = filter.admits(element);
        String tlc;
        try {
          Value v = (Value) tool.eval(body, Context.Empty.cons(binder, element), TLCState.Empty, TLCState.Empty,
              EvalControl.Clear, CostModel.DO_NOT_RECORD);
          tlc = v instanceof BoolValue ? (((BoolValue) v).val ? "TRUE" : "FALSE") : "error";
        } catch (RuntimeException ex) {
          tlc = "error";
        }
        boolean after = filter.admits(element);
        if (before != after) {
          unstable++;
        }
        if (tlc.equals("TRUE")) {
          tlcTrue++;
        } else if (tlc.equals("FALSE")) {
          tlcFalse++;
        } else {
          tlcError++;
        }
        if (!after) {
          refused++;
          if (!tlc.equals("FALSE")) {
            unsound.add(q.getKey() + "/" + e.getKey() + ": refused, TLC says " + tlc);
          }
        } else if (tlc.equals("FALSE")) {
          imprecise.add(q.getKey() + "/" + e.getKey());
        }
      }
    }
    System.out.println("filter-oracle:");
    System.out.println("filters=" + filters.size());
    System.out.println("elements=" + elements.size());
    System.out.println("tlcTrue=" + tlcTrue);
    System.out.println("tlcFalse=" + tlcFalse);
    System.out.println("tlcError=" + tlcError);
    System.out.println("refused=" + refused);
    System.out.println("unstable=" + unstable);
    System.out.println("unsound=" + unsound.size());
    System.out.println("admittedAlthoughFalse=" + imprecise.size());
    for (String s : unsound) {
      System.out.println("unsound: " + s);
    }
    for (String s : imprecise) {
      System.out.println("admitted although FALSE: " + s);
    }
    System.exit(unsound.isEmpty() && unstable == 0 ? 0 : 1);
  }
}
