package cn.edu.cinema.ui;

import java.util.*;

/** A block must fit entirely on one side of the aisle drawn by MainFrame. */
final class SeatSuggestion {
  static List<Integer> find(List<Map<String, Object>> seats, int size) {
    Map<Integer, Map<Integer, Integer>> available = new TreeMap<>();
    int rows = 0, cols = 0;
    for (var s : seats) {
      int row = Ui.number(s.get("rowNo")), col = Ui.number(s.get("colNo"));
      rows = Math.max(rows, row);
      cols = Math.max(cols, col);
      if (Ui.bool(s.get("active")) && !Ui.bool(s.get("sold")))
        available.computeIfAbsent(row, k -> new TreeMap<>()).put(col, Ui.number(s.get("id")));
    }
    double best = Double.POSITIVE_INFINITY;
    List<Integer> result = List.of();
    for (var row : available.entrySet())
      for (int start : row.getValue().keySet()) {
        int end = start + size - 1;
        if (cols >= 8 && start <= cols / 2 && end > cols / 2) continue;
        double dx = (start + end - cols - 1) / 2., dy = row.getKey() - (rows + 1) * .56;
        double score = dx * dx + dy * dy;
        if (score >= best) continue;
        var block = new ArrayList<Integer>();
        for (int col = start; col <= end; col++)
          if (row.getValue().containsKey(col)) block.add(row.getValue().get(col));
        if (block.size() == size) {
          result = block;
          best = score;
        }
      }
    return result;
  }
}
