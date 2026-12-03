# PDFから表を読み取ってそれをjava内の配列に保持する関数など（WSL2 / Ubuntu）

pdfでダウンロードできる成績通知書をどうにかして値や科目名などを取り込むjavaファイルとその中に定義された関数などの使い方．

ライブラリなどを読み込むため，ターミナル実行時にはライブラリダウンロードが入るため注意．テスト用なので許してね

## ファイルの大まかな役割

| ファイル | 概要 |
|---|---|
| `PdfGradeParser.java` | pdfの表を値に起こしてくれるもの. |
| `GradeRecord.java` | 読み取った値などを成績処理(優，良，可，不可などで管理)用のデータに変換． |
|`Transcript.java` | `GradeRecord.java`で読み取った成績のデータを使っていろいろなもの(GPAなど)を算出．|

## ファイル内の機能，関数

全ての関数はpublic classで定義済みなので，同じフォルダ内にファイルを置けば他javaファイル内でどこでも使用可能．

----
#### *補足* :メソッドとフィールドの違い

|  | フィールド | メソッド |
|----|----|----|
|中身|値，データ|処理の手順|
|例|`records`(科目のリスト)|`addRecord()`,`calculateGpa()`|
|書き<br>方|`型 名前;`(`=初期値`をつけることもある．)|`戻り値の型 名前(因数) {処理}`|
|`()`|つかない(データなので)|つく|
|使い<br>方|`obj.records`|`obj.calculateGpa()`|



メソッドは処理，フィールドはデータという感じ．


----

### PdfGradeParser.java 

関数`PdfGradeParser`を定義．このファイルでは以下のライブラリを用いている．

```java
import org.apache.pdfbox.pdmodel.PDDocument;
import technology.tabula.*;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;

import java.io.File;
import java.io.IOException;
import java.util.List;
```

上3つがpdfからデータを読み取るときに必要なライブラリ．


----
#### メソッド`parse`の流れ
----

**定義の説明**

- `parse`:メソッド.`Transcript`オブジェクトを返す．すなわち，のちに処理するGPA算出などを行う`Transcript`オブジェクトによって定義される`transcript`関数に渡すためにこのメソッドが返す型が`Transcript`となっている．

- `FilepdfFill`:引数であり，読み込むpdfファイル．

- `throwsIOException`:ファイルが見つからない，読み込めないなどの出力エラー時に例外で呼び出し元に投げるもの．ここはよくわからないので詳細はAI君に聞いてください．

---

**実際の流れ**

```java
PDDocument document = PDDocument.load(pdfFile)) {
            ObjectExtractor extractor = new ObjectExtractor(document);
            SpreadsheetExtractionAlgorithm sea = new SpreadsheetExtractionAlgorithm();
...
```
ここではpdfで与えられた表をうまく表形式でよみとるものをあらかじめ準備しておく感じ．

PDFBoxでpdfを開く．`try(...)`は処理が終わると自動で閉じてくれるようなjava特有の書き方．
`SpreadsheetExtractionAlgorithm`は罫線に区切られた表を読み取る形式．

```java
PageIterator pages = extractor.extract();
            while (pages.hasNext()) {
                Page page = pages.next();
                List<Table> tables = sea.extract(page);
...
```
ここでPDFを1ページずつ取り出しながら，そのページにある表をすべて抽出する．

```java
for (Table table : tables) {
                    for (List<RectangularTextContainer> row : table.getRows()) {
                        // 38列あるメインの成績表テーブルのみを対象にする
                        if (row.size() < 30) continue;
```
芝浦工業大学の成績表をもとにして抽出するべきものを選ぶ．

これより下は表の取るべきものを反映させて`extractBlock`に渡し，すべての科目が入った`transcript`を返す．

---


### GradeRecord.java

**定義の説明**

データを入れておくための専用クラスである`record`を`public record GradeRecord(...)`によって以下のものを生成する．

- コンストラクタ`new GradeRecord(courseName, credits, grade)`

- 値を取り出すメソッド`courseName()`,`credits()`,`grade()`

- `toString()`,`equals()`,`hashCode()`

フィールドは変更できない．一度作ると書き換えることができないことに注意すること．



----
#### 各メソッドの流れ
----

```java
public String normalizedGrade() {
        return grade.replace("*", "").trim().toUpperCase();
    }
    ...
```

`nomalizedGrade()`メソッドは評価の文字を与える．再履修(`*`)と空白を消し，大文字にする．下3つのメソッドは全てこれを用いて判断する．

```java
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
    ...
```
`getGradePoint()`メソッドは評価を数値に変換する．この時，のちにGPA算出などを行うため，double型で与えられていることに注意．

```java
public boolean isGpaTarget() {
        String g = normalizedGrade();
        return g.equals("S") || g.equals("A") || g.equals("B")
            || g.equals("C") || g.equals("D") || g.equals("F");
    }
    ...
```
`isGpaTarget()`メソッドはGPAの科目に入れるかどうかを判定．認定科目(N)などは計算に入れない．ここら辺を入れるかどうかは，のちにグループ内で決めたほうがいいかなの気持ち．


```java
public boolean isPassed() {
        String g = normalizedGrade();
        return g.equals("S") || g.equals("A") || g.equals("B")
            || g.equals("C") || g.equals("N");
    }
    ...
```

`isPassed()`メソッドは単位を入れたかどうかを返す．(S,A,B,C,N)なら`true`を返す．


----
### Transcript.java

**定義の説明**

`Transcript`は成績表全体を表すクラス．`GradeRecord`をリストにまとめてもち，GPAや取得単位数を計算する．

----
#### 各メソッドやフィールドの流れ
----

**フィールド**

```java
private final List<GradeRecord> records = new ArrayList<>();
...
```
各科目を入れておくリスト．`private`なので外からは直接触れることができないので外から書き直すことなども不可．`final`はリストそのものを別リストに差し替えることを不可能にするもの．中身の追加などは可能．

```java
public void addRecord(GradeRecord record) {
        records.add(record);
    }
    ...
```
`addRecord()`メソッドは受け取った`GradeRecord`をリストに追加する．`PdfGradeParser`から呼ばれる．

```java
public List<GradeRecord> getRecords() {
        return Collections.unmodifiableList(records);
    }
    ...
```
`getRecords()`メソッドは科目一覧を返す．ただし，`Collections.unmodifiableList`で**読み取り専用**として返すため，外から勝手に追加，削除がされない．

```java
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
```
`calculateGpa()`メソッドは以下のような処理を行う．

1. 全科目をループで1つずつ見る．

2. GPA対象外なら`continue`で飛ばす．

3. 「単位数 ×　GP」を`totalPoints`に単位数`totalCredits`に足していく．

4. 対称科目が0件の場合，0で割らないために`0.0`で返す．

5. `totalPoints / totalCredits`を計算し，少数第2位まで丸めて返す．


```java
public double getEarnedCredits() {
        return records.stream()
                .filter(GradeRecord::isPassed)
                .mapToDouble(GradeRecord::credits)
                .sum();
    }
```
`getEarnedCredits()`メソッドは合格した科目の単位数を合計する．書き方がStreamなので変な感じだが，`.stream()`内では，以下のコードと同じ．

```java 
double sun = 0.0;
for (int i = 0; i < (int)records.size(); i++){
    GradeRecord r = records.get(i);
    if(r.isPassed()) sum += r.credits();
}return sum;
```
*----おお！なんて見慣れたfor文なんだ！！！！*

### Main.java

**各メソッドなどの流れ**

```java
public static void main(String[] args) 
```
javaのプログラムは必ずここから実行される，`static`がついているので`new Main()`でオブジェクトを作らなくても実行可能．

```java
 File pdfFile = new File("成績通知書_null.pdf");
```
コメントアウトにも書かれているが，ここに同じ階層に置いた成績通知書のpdf名を書くと，ここから読み取ってくれる．

```java 
PdfGradeParser parser = new PdfGradeParser();
            Transcript transcript = parser.parse(pdfFile);
```
`parse()`メソッドを呼んでいる部分．`parse()`の中で`GradeRecord`が1科目ずつ作られ，`Transcript`に追加される．


また，科目一覧の表示を拡張for文で回して`printf`で表示している．各表示に対して読んでいるメソッドは以下の通り．

|表示|読んでいるメソッド|
|---|---|
|科目数|`getRecords().size()`|
|取得合計単位数|`getEarnedCredits()`|
|累積GPA|`calculateGpa()`|






## コンパイルに関して

外部ライブラリを用いているためこのファイルすべてを実行する際は，外部ライブラリのダウンロードを行う必要がある．(これをしないとライブラリがなき状態でコンパイルエラーになる．)

```Bash
javac -encoding UTF-8 -cp ".:tabula.jar" Main.java PdfGradeParser.java Transcript.java GradeRecord.java
```
これを最初にターミナルに打ち込む．その後，

```Bash
java -cp ".:tabula.jar" Main
```
と打ち込めば，成績表のデータをjavaに落とし込んで，GPAなどを算出することができる．この時，Mainを実行することによってほかの関数も動くという構造になっているので，一つ一つのファイルをコンパイルする必要はない．とりあえず，上のコマンドを打てばどうにかなる．








