package com.example.azotamini.core.utils;

/**
 * Lớp trợ giúp sắp xếp danh sách (List Sort Helper).
 * Hỗ trợ so sánh các trường có thể null (Timestamp, Score) theo hướng giảm dần (DESC) hoặc tăng dần (ASC)
 * và tự động giải quyết các trường hợp bằng nhau (Tie-break).
 */
public class ListSortHelper {

    /** Các trường tiêu chí sắp xếp */
    public enum SortField {
        /** Sắp xếp theo thời gian */
        TIME,
        /** Sắp xếp theo điểm số */
        SCORE
    }

    /** Hướng sắp xếp */
    public enum SortDirection {
        /** Giảm dần (Mới nhất / Điểm cao nhất) */
        DESC,
        /** Tăng dần (Cũ nhất / Điểm thấp nhất) */
        ASC
    }

    /**
     * So sánh 2 giá trị kiểu Long (có thể null) theo hướng sắp xếp chỉ định. Các giá trị null sẽ bị xếp xuống cuối (NULLS LAST).
     *
     * @param a          Giá trị Long thứ nhất
     * @param b          Giá trị Long thứ hai
     * @param dir        Hướng sắp xếp (DESC/ASC)
     * @param tieBreakA Giá trị phụ dùng để phân định hòa của đối tượng A
     * @param tieBreakB Giá trị phụ dùng để phân định hòa của đối tượng B
     * @return Kết quả so sánh (-1, 0, 1)
     */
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

    /**
     * So sánh 2 giá trị kiểu Double (điểm số, có thể null) theo hướng sắp xếp chỉ định.
     * Nếu điểm bằng nhau, tự động sắp xếp theo thời gian mới nhất (Tie-break by time).
     *
     * @param a     Điểm số thứ nhất
     * @param b     Điểm số thứ hai
     * @param dir   Hướng sắp xếp (DESC/ASC)
     * @param timeA Thời gian tương ứng của đối tượng A
     * @param timeB Thời gian tương ứng của đối tượng B
     * @return Kết quả so sánh (-1, 0, 1)
     */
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
