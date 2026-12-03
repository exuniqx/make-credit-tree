import org.apache.pdfbox.pdmodel.PDDocument;
import technology.tabula.*;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class PdfGradeParser {

    public Transcript parse(File pdfFile) throws IOException {
        Transcript transcript = new Transcript();

        try (PDDocument document = PDDocument.load(pdfFile)) {
            ObjectExtractor extractor = new ObjectExtractor(document);
            SpreadsheetExtractionAlgorithm sea = new SpreadsheetExtractionAlgorithm();

            PageIterator pages = extractor.extract();
            while (pages.hasNext()) {
                Page page = pages.next();
                List<Table> tables = sea.extract(page);

                for (Table table : tables) {
                    for (List<RectangularTextContainer> row : table.getRows()) {
                        // 38列あるメインの成績表テーブルのみを対象にする
                        if (row.size() < 30) continue;

                        // 左ブロック(0始まり)、中央ブロック(10始まり)、右ブロック(20始まり)をそれぞれ抽出
                        int[] blockOffsets = {0, 10, 20};
                        for (int offset : blockOffsets) {
                            extractBlock(row, offset, transcript);
                        }
                    }
                }
            }
        }
        return transcript;
    }

    private void extractBlock(List<RectangularTextContainer> row, int offset, Transcript transcript) {
        if (row.size() <= offset + 4) return;

        // 改行で複数科目が1セルにまとまっている場合があるため、改行ごとに分割する
        String[] names   = splitLines(row.get(offset).getText());     // 科目名
        String[] credits = splitLines(row.get(offset + 3).getText()); // 単位数
        String[] grades  = splitLines(row.get(offset + 4).getText()); // 評価

        int count = Math.min(names.length, Math.min(credits.length, grades.length));
        for (int i = 0; i < count; i++) {
            String courseName = names[i].trim();
            String creditStr  = credits[i].trim();
            String grade      = grades[i].trim();

            if (courseName.isEmpty() || creditStr.isEmpty() || grade.isEmpty()) {
                continue;
            }

            try {
                double creditVal = Double.parseDouble(creditStr);
                transcript.addRecord(new GradeRecord(courseName, creditVal, grade));
            } catch (NumberFormatException e) {
                // 単位数が数値でない行（見出しやカテゴリ名など）はスキップ
            }
        }
    }

    private String[] splitLines(String text) {
        return text.replace("\r", "").split("\n");
    }
}