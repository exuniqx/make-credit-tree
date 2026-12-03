import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Transcript {
    private final List<GradeRecord> records = new ArrayList<>();

    public void addRecord(GradeRecord record) {
        records.add(record);
    }

    public List<GradeRecord> getRecords() {
        return Collections.unmodifiableList(records);
    }

    /**
     * 累積GPAを算出する
     * 計算式: Σ(単位数 × GP) / Σ(GPA対象科目の単位数)
     */
    public double calculateGpa() {
        double totalPoints = 0.0;
        double totalCredits = 0.0;

        for (GradeRecord record : records) {
            if (!record.isGpaTarget()) {
                continue;
            }
            totalPoints += record.credits() * record.getGradePoint();
            totalCredits += record.credits();
        }

        if (totalCredits == 0.0) {
            return 0.0;
        }
        // 小数点第3位を四捨五入して第2位まで返す例
        return Math.round((totalPoints / totalCredits) * 100.0) / 100.0;
    }

    /**
     * 取得済み合計単位数を算出する（F/不可 を除く）rに単位数足していく．
     */
    // public double getEarnedCredits() {
        // double sum = 0.0;
        // for(GradeRecord r : records) {
        //     if(!r.grade().equals("F") && !r.grade().equals("D") && !r.grade().equals("不可")){
        //         sum += r.credits();
        //     }
        // }
        // return sum;
        /**
     * 取得済み合計単位数を算出する（合格科目 S, A, B, C, N のみ）
     */
    public double getEarnedCredits() {
        return records.stream()
                .filter(GradeRecord::isPassed)
                .mapToDouble(GradeRecord::credits)
                .sum();
    }
        
    
}