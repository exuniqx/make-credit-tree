import java.io.File;

public class Main {
    public static void main(String[] args) {
        // 1. テストしたいPDFファイルのパスを指定
        File pdfFile = new File("成績通知書_null.pdf");

        try {
            // 2. PDFを読み取って成績データ(Transcript)に変換
            PdfGradeParser parser = new PdfGradeParser();
            Transcript transcript = parser.parse(pdfFile);

            // 3. 読み取れた科目の一覧を表示（デバッグ確認用）
            System.out.println("=== 読み取り結果一覧 ===");
            for (GradeRecord record : transcript.getRecords()) {
                System.out.printf("科目: %s | 単位: %.1f | 評価: %s%n",
                        record.courseName(), record.credits(), record.grade());
            }

            // 4. 集計結果を表示
            System.out.println("======================");
            System.out.println("読み込んだ科目数: " + transcript.getRecords().size());
            System.out.println("取得合計単位数: " + transcript.getEarnedCredits());
            System.out.println("累積GPA: " + transcript.calculateGpa());

        } catch (Exception e) {
            System.err.println("PDFの読み込み中にエラーが発生しました:");
            e.printStackTrace();
        }
    }
}