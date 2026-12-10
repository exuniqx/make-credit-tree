package com.example.curriculum;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

public class CurriculumExcelLoader {

    /** src/main/resources 配下に置いたExcelファイルのクラスパス上の場所 */
    public static final String DEFAULT_RESOURCE = "/curriculum/curriculum_plans.xlsx";

    private static final String[] TERMS = {"1春", "1秋", "2春", "2秋", "3春", "3秋", "4春", "4秋"};

    /**
     * クラスパス上の既定のExcelファイルを読み込む
     */
    public static Map<String, CategoryPlan> loadAllPlans() throws IOException {
        return loadAllPlans(DEFAULT_RESOURCE);
    }

    /**
     * クラスパス上のExcelファイルを読み込み、シート名をキーとした全カテゴリーのMapを返す
     *
     * @param resourcePath クラスパス上のパス（例: "/curriculum/curriculum_plans.xlsx"）
     */
    public static Map<String, CategoryPlan> loadAllPlans(String resourcePath) throws IOException {
        try (InputStream is = CurriculumExcelLoader.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new FileNotFoundException("クラスパス上にExcelファイルが見つかりません: " + resourcePath);
            }
            return loadAllPlans(is);
        }
    }

    /**
     * 任意のストリームからExcelを読み込み、シート名をキーとした全カテゴリーのMapを返す
     * （ストリームのクローズは呼び出し側の責任）
     */
    public static Map<String, CategoryPlan> loadAllPlans(InputStream is) throws IOException {
        Map<String, CategoryPlan> allPlans = new LinkedHashMap<>();

        try (Workbook workbook = new XSSFWorkbook(is)) {

            // 数式のキャッシュ値を最新化
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            evaluator.evaluateAll();

            // 全シートを走査
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                String sheetName = sheet.getSheetName();

                // サマリーシートは集計用なのでスキップし、個別10シートを格納
                if ("全体比較サマリー".equals(sheetName)) {
                    continue;
                }

                CategoryPlan plan = parseCategorySheet(sheet, evaluator);
                allPlans.put(sheetName, plan);
            }
        }
        return allPlans;
    }

    private static CategoryPlan parseCategorySheet(Sheet sheet, FormulaEvaluator evaluator) {
        CategoryPlan plan = new CategoryPlan();
        plan.sheetName = sheet.getSheetName();
        plan.title = getString(sheet.getRow(0).getCell(0));       // A1
        plan.description = getString(sheet.getRow(2).getCell(0)); // A3

        // 3行目（index 2）の集計ダッシュボードを読み込み
        Row dashRow = sheet.getRow(2);
        for (int t = 0; t < TERMS.length; t++) {
            int val = getInt(dashRow.getCell(8 + t), evaluator); // I3(8)〜P3(15)
            plan.termCredits.put(TERMS[t], val);
        }
        plan.totalValidCredits  = getInt(dashRow.getCell(16), evaluator); // Q3
        plan.totalAllCredits    = getInt(dashRow.getCell(17), evaluator); // R3
        plan.sougouEnCredits    = getInt(dashRow.getCell(18), evaluator); // S3
        plan.sougouJinCredits   = getInt(dashRow.getCell(19), evaluator); // T3
        plan.englishCredits     = getInt(dashRow.getCell(20), evaluator); // U3
        plan.basicCredits       = getInt(dashRow.getCell(21), evaluator); // V3
        plan.systemInfoCredits  = getInt(dashRow.getCell(22), evaluator); // W3
        plan.specializedCredits = getInt(dashRow.getCell(23), evaluator); // X3
        plan.judgment           = getString(dashRow.getCell(24), evaluator); // Y3

        // 6行目（index 5）以降の全科目行を読み込み
        for (int r = 5; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null || row.getCell(3) == null) continue;

            CourseRecord course = new CourseRecord();
            course.no            = getInt(row.getCell(0), evaluator);
            course.category      = getString(row.getCell(1));
            course.subCategory   = getString(row.getCell(2));
            course.code          = getString(row.getCell(3));
            course.name          = getString(row.getCell(4));
            course.credits       = getInt(row.getCell(5), evaluator);
            course.reqType       = getString(row.getCell(6));
            course.openTerm      = getString(row.getCell(7));
            course.earnedCredits = getInt(row.getCell(16), evaluator);
            course.note          = getString(row.getCell(17));

            // I列(8)〜P列(15)のどこに "●" があるか確認
            for (int t = 0; t < TERMS.length; t++) {
                String mark = getString(row.getCell(8 + t));
                if ("●".equals(mark)) {
                    course.takenTerm = TERMS[t];
                    break;
                }
            }
            plan.allCourses.add(course);
        }
        return plan;
    }

    // --- セル値取得用の安全ヘルパーメソッド ---
    private static String getString(Cell cell) {
        return getString(cell, null);
    }

    private static String getString(Cell cell, FormulaEvaluator evaluator) {
        if (cell == null) return "";
        CellType type = (cell.getCellType() == CellType.FORMULA && evaluator != null)
                ? evaluator.evaluateFormulaCell(cell)
                : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            default -> "";
        };
    }

    private static int getInt(Cell cell, FormulaEvaluator evaluator) {
        if (cell == null) return 0;
        CellType type = (cell.getCellType() == CellType.FORMULA && evaluator != null)
                ? evaluator.evaluateFormulaCell(cell)
                : cell.getCellType();
        if (type == CellType.NUMERIC) {
            return (int) Math.round(cell.getNumericCellValue());
        }
        return 0;
    }
}
