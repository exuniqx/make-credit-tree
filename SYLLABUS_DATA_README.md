# シラバスデータ（JSONマスタ）管理ガイド

本プロジェクト（Make Credit Tree）で利用している、芝浦工業大学システム理工学部・数理科学科（2025年度カリキュラム）のシラバスデータに関する保存場所・構成・利用方法のまとめです。

---

## 1. ファイルの保存場所

シラバスから抽出したJSONデータは、Spring Boot のリソースディレクトリ内に配置しています。

* **専門科目データ（抽出済み・91科目）**
  * `src/main/resources/syllabus_courses_2025.json`
* **共通科目データ（必要に応じて追加）**
  * `src/main/resources/syllabus_common_2025.json`
  * ※ 配置するとアプリ起動時に自動で読み込まれ、科目コードで重複排除されます。

---

## 2. JSONデータの構造

各科目は以下の5つの項目を持つオブジェクト配列として保存されています。

```json
[
  {
    "category": "エンジニアリテラシー科目",
    "code": "30250100",
    "name": "統計学基礎",
    "credits": 1,
    "url": "https://syllabus.sic.shibaura-it.ac.jp/syllabus/2026/sys/155336.html?y=2025&g=V00&c=A"
  }
]
```

| フィールド名 | 型 | 説明 |
| :--- | :--- | :--- |
| `category` | String | 科目区分（例：エンジニアリテラシー科目、社会科学系科目 など） |
| `code` | String | 8桁の科目コード（例：`30250100`） |
| `name` | String | 科目名（例：`統計学基礎`） |
| `credits` | int | 単位数 |
| `url` | String | 個別シラバスページの直リンクURL |

---

## 3. アプリケーションでの利用方法

`src/main/java/com/example/ShibauraSyllabusService.java` が以下の処理を担当しています。

1. **起動時の自動ロード（`@PostConstruct`）**
   * `ClassPathResource` を経由して `src/main/resources/` 内のJSONファイルを読み込み、メモリ上に全科目リストを保持します。
2. **インクリメンタル検索（`searchCourseNames`）**
   * `CourseProgressView.java` の検索ボックスに入力された文字列に対し、科目名・科目コード・科目区分で部分一致検索を行います。
3. **成績評価割合の取得・フォールバック（`fetchCourseDetail`）**
   * 選択された科目の `url` へ Jsoup でアクセスし、縦型・横型どちらの成績評価テーブルからも「試験・小テスト・課題・出席」の割合（合計100%）を抽出します。
   * 学外ネットワーク等で取得できない場合やパースに失敗した場合は、講義・演習区分に応じた標準初期値へフォールバックします。

---

## 4. 確認・メンテナンス用コマンド

WSL のターミナル（プロジェクトルートディレクトリ）で実行できます。

### ファイルの存在・サイズ確認
```bash
ls -lh src/main/resources/syllabus*.json
```

### 先頭データの確認
```bash
head -n 15 src/main/resources/syllabus_courses_2025.json
```

### ファイルの場所を見失った場合の検索
```bash
find ~ -name "*syllabus*.json" 2>/dev/null
```

### 起動・読み込み確認
```bash
./mvnw spring-boot:run
```
起動ログに `✅ Loaded 91 SIT syllabus courses.` と表示されれば、JSONの読み込みは正常です。

---

## 5. 関連ファイル一覧

* `src/main/resources/syllabus_courses_2025.json`：科目マスタデータ
* `src/main/java/com/example/ShibauraSyllabusService.java`：JSON読み込み・検索・スクレイピング処理
* `src/main/java/com/example/CourseProgressView.java`：科目進捗管理・単位シミュレーション画面