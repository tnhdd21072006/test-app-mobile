package com.example.azotamini.core.utils;

public class ListSortHelper {

    public enum SortField {
        TIME,
        SCORE
    }

    public enum SortDirection {
        DESC, // Mới nhất / Cao nhất
        ASC   // Cũ nhất / Thấp nhất
    }

    public static int compareNullableLong(Long a, Long b, SortDirection dir, long tieBreakA, long tieBreakB) {
        if (a == null && b == null) {
            return Long.compare(tieBreakB, tieBreakA);
        }
        if (a == null) return 1;  // NULLS LAST
        if (b == null) return -1; // NULLS LAST

        int cmp;
        if (dir == SortDirection.DESC) {
            cmp = Long.compare(b, a); // Newest/largest first
        } else {
            cmp = Long.compare(a, b); // Oldest/smallest first
        }

        if (cmp == 0) {
            return Long.compare(tieBreakB, tieBreakA); // Tie-break newest first
        }
        return cmp;
    }

    public static int compareNullableDouble(Double a, Double b, SortDirection dir, Long timeA, Long timeB) {
        if (a == null && b == null) {
            return compareNullableLong(timeA, timeB, SortDirection.DESC, 0, 0);
        }
        if (a == null) return 1;  // NULLS LAST
        if (b == null) return -1; // NULLS LAST

        int cmp;
        if (dir == SortDirection.DESC) {
            cmp = Double.compare(b, a); // Highest score first
        } else {
            cmp = Double.compare(a, b); // Lowest score first
        }

        if (cmp == 0) {
            return compareNullableLong(timeA, timeB, SortDirection.DESC, 0, 0); // Tie-break newest time first
        }
        return cmp;
    }
}
