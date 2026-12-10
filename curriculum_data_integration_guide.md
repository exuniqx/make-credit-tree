# 数理科学科 履修モデルデータ連携ガイド

このドキュメントでは、`curriculum_plans.xlsx` および関連する3つのJavaクラス（`com.example.curriculum` パッケージ）の役割と、プログラムからのデータの呼び出し方について説明します。

## 1. ファイル構成とそれぞれの役割

プロジェクト内では、データを保持するExcelファイルと、それをJavaのオブジェクトとして扱うための3つのクラスで構成されています。

### 推奨ディレクトリ構成（Maven / Gradle 標準構成）

クラスパス経由で安全にExcelを読み込むため、以下のように配置することを前提としています。

```text
プロジェクトルート/
└── src/
    └── main/
        ├── java/
        │   └── com/
        │       └── example/
        │           └── curriculum/
        │               ├── CategoryPlan.java          # 1カテゴリー（1シート）分のデータモデル
        │               ├── CourseRecord.java          # 1科目（1行）分のデータモデル
        │               └── CurriculumExcelLoader.java # Excel解析・データ読み込みエンジン
        └── resources/
            └── curriculum/
                └── curriculum_plans.xlsx            # 全10カテゴリーの履修モデルデータ
```

### 各ファイルの詳細

1. **`curriculum_plans.xlsx`（データソース）**
   * 芝浦工業大学 システム理工学部 数理科学科（一般プログラム）における、全10カテゴリーの4年間履修モデルを格納したExcelファイルです。
   * 「全体比較サマリー」シートと、個別10カテゴリーのシート（`01_アカデミック・研究` 〜 `10_公務員・総合職`）で構成されています。

2. **`CourseRecord.java`（1科目分のデータモデル）**
   * Excelシート内の1行分（1科目）のデータを保持するクラスです。
   * 科目番号（`code`）、科目名称（`name`）、単位数（`credits`）、区分（`reqType`）に加え、どの学期に履修するか（`takenTerm`：`"1春"`〜`"4秋"`、未履修は `null`）を保持します。
   * `isTaken()` メソッドで「その科目を履修するかどうか」を `boolean` で判定できます。

3. **`CategoryPlan.java`（1カテゴリー分のデータモデル）**
   * Excelシート内の1シート分（1つの進路カテゴリー）のデータを丸ごと保持するクラスです。
   * シート上部（3行目）のダッシュボード集計結果（学期別単位数 `termCredits`、卒業算入計 `totalValidCredits`、区分別単位数、総合判定 `judgment`）をフィールドとして持ちます。
   * シート内の全科目リスト（`allCourses`）を保持しており、`getTakenCourses()` を呼ぶことで**履修予定（`●`がついている）の科目だけ**を簡単に抽出できます。

4. **`CurriculumExcelLoader.java`（読み込み処理クラス）**
   * `curriculum_plans.xlsx` を Apache POI を用いて読み込み、全シートのデータを解析して `Map<String, CategoryPlan>` の形に変換して返すローダークラスです。
   * 読み込み時にExcel内の数式（`SUMIFS` や `IF` など）を自動再計算（`evaluator.evaluateAll()`）し、最新の集計値と判定結果を取得します。

## 2. データの呼び出し方（基本的な使い方）

`CurriculumExcelLoader.loadAllPlans()` を呼び出すだけで、全10カテゴリーのシートデータがメモリ上の `Map` に格納されます。

### サンプルコード

```java
package com.example.curriculum;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        try {
            // 1. 既定のパス（/curriculum/curriculum_plans.xlsx）から全データを一括読み込み
            // キー：シート名（例: "01_アカデミック・研究"）、値：CategoryPlanオブジェクト
            Map<String, CategoryPlan> allPlans = CurriculumExcelLoader.loadAllPlans();

            // 2. 全カテゴリーのサマリー情報を一覧表示する
            System.out.println("=== 全10カテゴリー 単位・判定一覧 ===");
            for (CategoryPlan plan : allPlans.values()) {
                System.out.printf("【%s】 卒業算入: %d単位 / 総履修: %d単位 / 判定: %s%n",
                        plan.sheetName,
                        plan.totalValidCredits,
                        plan.totalAllCredits,
                        plan.judgment);
            }

            // 3. 特定のカテゴリー（シート名指定）のデータを取得する
            CategoryPlan itPlan = allPlans.get("06_システム開発・SIer");
            if (itPlan != null) {
                System.out.println("\n=== " + itPlan.title + " の学期別単位数 ===");
                itPlan.termCredits.forEach((term, credits) -> 
                    System.out.println(term + ": " + credits + "単位")
                );

                // 4. 履修予定の科目だけを取得し、特定の学期（例: "2春"）で絞り込む
                System.out.println("\n=== 2年春学期の履修科目 ===");
                List<CourseRecord> spring2Courses = itPlan.getTakenCourses().stream()
                        .filter(course -> "2春".equals(course.takenTerm))
                        .toList();

                for (CourseRecord c : spring2Courses) {
                    System.out.println(c); // [科目番号] 科目名称 (単位) | 履修: 2春
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
```