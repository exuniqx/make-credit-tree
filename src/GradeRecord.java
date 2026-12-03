public record GradeRecord(
        String courseName, // 科目名
        double credits,    // 単位数
        String grade       // 評価
) {
    /**
     * 再履修の「*」などを取り除いた純粋な評価文字列を返す（例: "*A" -> "A"）
     */
    public String normalizedGrade() {
        return grade.replace("*", "").trim().toUpperCase();
    }

    /**
     * 評価文字列をGP（グレードポイント）に変換する
     * S=4.0, A=4.0, B=3.0, C=2.0, D=1.0, F=0.0
     */
    public double getGradePoint() {
        return switch (normalizedGrade()) {
            case "S", "A", "優" -> 4.0;
            case "B", "良"      -> 3.0;
            case "C", "可"      -> 2.0;
            case "D"            -> 1.0;
            case "F", "不可"    -> 0.0;
            default             -> 0.0;
        };
    }

    /**
     * GPAの計算対象科目かどうか（S, A, B, C, D, F のみ計算対象にする）
     */
    public boolean isGpaTarget() {
        String g = normalizedGrade();
        return g.equals("S") || g.equals("A") || g.equals("B")
            || g.equals("C") || g.equals("D") || g.equals("F");
    }

    /**
     * 単位を修得済みかどうか（合格評価 S, A, B, C, N のみ true）
     */
    public boolean isPassed() {
        String g = normalizedGrade();
        return g.equals("S") || g.equals("A") || g.equals("B")
            || g.equals("C") || g.equals("N");
    }
}