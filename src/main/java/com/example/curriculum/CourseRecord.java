package com.example.curriculum;

/**
 * 1科目分のデータと履修状況を表すクラス
 */
public class CourseRecord {
    public int no;                  // A列: No.
    public String category;         // B列: 大区分
    public String subCategory;      // C列: 中区分
    public String code;             // D列: 科目番号
    public String name;             // E列: 科目名称
    public int credits;             // F列: 単位
    public String reqType;          // G列: 区分（必修・選択など）
    public String openTerm;         // H列: 開講時期
    public String takenTerm;        // I〜P列: 履修する学期（"1春"〜"4秋"、未履修なら null）
    public int earnedCredits;       // Q列: 修得単位
    public String note;             // R列: 備考

    public boolean isTaken() {
        return takenTerm != null && !takenTerm.isEmpty();
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%d単位) | 履修: %s",
                code, name, credits, isTaken() ? takenTerm : "未履修");
    }
}
