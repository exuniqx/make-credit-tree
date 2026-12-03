package com.example;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.util.ArrayList;
import java.util.List;

@Route("course-progress")
@PageTitle("科目進捗・単位シミュレーション | Make Credit Tree")
public class CourseProgressView extends VerticalLayout {

    // --- シラバス評価割合（実際はDBのEntityから取得） ---
    private final int examWeight = 50;       // 期末テスト 50%
    private final int assignmentWeight = 30; // 課題・レポート 30%
    private final int attendanceWeight = 20; // 平常点・出席 20%

    // --- 状態管理用フィールド ---
    private boolean isExerciseCourse = false; // false: 講義(上限4回), true: 演習(上限2回)
    private int presentCount = 5;
    private int absentCount = 1;
    private int expectedExamPercent = 70;     // テスト予想得点率 (0〜100%)
    private final List<AssignmentEntry> assignments = new ArrayList<>();

    // --- UIコンポーネント（再描画用） ---
    private final Div alertBanner = new Div();
    private final Span totalScoreLabel = new Span();
    private final Span breakdownLabel = new Span();
    private final Div assignmentBar = new Div();
    private final Div examBar = new Div();
    private final Div attendanceBar = new Div();

    private final Span attendanceStatusLabel = new Span();
    private final VerticalLayout assignmentListLayout = new VerticalLayout();

    // 課題1件分のデータを保持する内部クラス
    private static class AssignmentEntry {
        String title;
        int selfEvaluatedPercent; // 0〜100%

        AssignmentEntry(String title, int selfEvaluatedPercent) {
            this.title = title;
            this.selfEvaluatedPercent = selfEvaluatedPercent;
        }
    }

    public CourseProgressView() {
        setMaxWidth("800px");
        setMargin(true);
        setPadding(true);
        setSpacing(true);

        // 初期サンプル課題データ
        assignments.add(new AssignmentEntry("第1回レポート", 80));
        assignments.add(new AssignmentEntry("第2回演習課題", 60));

        // 1. ヘッダー＆科目区分切替
        H2 title = new H2("線形代数学Ⅰ - 単位取得シミュレーター");
        Span syllabusInfo = new Span(
            String.format("シラバス評価基準：テスト %d%% / 課題 %d%% / 出席点 %d%%",
                examWeight, assignmentWeight, attendanceWeight)
        );
        syllabusInfo.getStyle().set("color", "var(--lumo-secondary-text-color)");

        RadioButtonGroup<String> courseTypeGroup = new RadioButtonGroup<>();
        courseTypeGroup.setLabel("科目区分（欠席上限ルール）");
        courseTypeGroup.setItems("講義科目（欠席4回までセーフ）", "演習・実験科目（欠席2回までセーフ）");
        courseTypeGroup.setValue("講義科目（欠席4回までセーフ）");
        courseTypeGroup.addValueChangeListener(e -> {
            isExerciseCourse = e.getValue().startsWith("演習");
            recalculateAndRender();
        });

        // 2. アラートバナー＆積み上げ式プログレスバー領域
        setupAlertBanner();
        VerticalLayout progressCard = createProgressCard();

        // 3. 入力セクション（出席・テスト予想・課題リスト）
        VerticalLayout attendanceCard = createAttendanceCard();
        VerticalLayout examCard = createExamCard();
        VerticalLayout assignmentCard = createAssignmentCard();

        add(title, syllabusInfo, courseTypeGroup, alertBanner, progressCard,
            attendanceCard, examCard, assignmentCard);

        // 初回計算＆描画
        recalculateAndRender();
    }

    /**
     * 警告アラートバナーの初期設定
     */
    private void setupAlertBanner() {
        alertBanner.setWidthFull();
        alertBanner.getStyle()
            .set("padding", "12px 16px")
            .set("border-radius", "8px")
            .set("font-weight", "bold")
            .set("box-sizing", "border-box");
    }

    /**
     * 積み上げ式プログレスバーのカード構築
     */
    private VerticalLayout createProgressCard() {
        VerticalLayout card = createCardLayout();

        HorizontalLayout header = new HorizontalLayout(totalScoreLabel, breakdownLabel);
        header.setWidthFull();
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setAlignItems(FlexComponent.Alignment.BASELINE);

        totalScoreLabel.getStyle().set("font-size", "1.4rem").set("font-weight", "bold");
        breakdownLabel.getStyle().set("font-size", "0.9rem").set("color", "#555");

        // プログレスバー外枠（相対配置にして60点ラインを重ねる）
        Div barWrapper = new Div();
        barWrapper.setWidthFull();
        barWrapper.getStyle()
            .set("position", "relative")
            .set("height", "32px")
            .set("background-color", "#e9ecef")
            .set("border-radius", "6px")
            .set("overflow", "hidden")
            .set("display", "flex");

        // 積み上げ要素：課題（青）・テスト（緑）・出席（黄）
        styleSegment(assignmentBar, "#3b82f6"); // Blue
        styleSegment(examBar, "#10b981");       // Green
        styleSegment(attendanceBar, "#f59e0b"); // Amber

        // 60点（単位取得ボーダーライン）の縦線マーカー
        Div passLine = new Div();
        passLine.getStyle()
            .set("position", "absolute")
            .set("left", "60%")
            .set("top", "0")
            .set("bottom", "0")
            .set("width", "3px")
            .set("background-color", "#ef4444")
            .set("z-index", "10");

        barWrapper.add(assignmentBar, examBar, attendanceBar, passLine);

        // 凡例（レジェンド）
        HorizontalLayout legend = new HorizontalLayout(
            createLegendItem("#3b82f6", "課題見込み"),
            createLegendItem("#10b981", "テスト予想"),
            createLegendItem("#f59e0b", "出席点"),
            createLegendItem("#ef4444", "合格ライン(60点)")
        );
        legend.getStyle().set("font-size", "0.85rem");

        card.add(new H3("現在の獲得見込み点数"), header, barWrapper, legend);
        return card;
    }

    private void styleSegment(Div bar, String color) {
        bar.getStyle()
            .set("height", "100%")
            .set("background-color", color)
            .set("transition", "width 0.25s ease"); // スムーズに伸縮させる
    }

    private HorizontalLayout createLegendItem(String color, String text) {
        Div dot = new Div();
        dot.getStyle()
            .set("width", "12px")
            .set("height", "12px")
            .set("border-radius", "3px")
            .set("background-color", color);
        HorizontalLayout item = new HorizontalLayout(dot, new Span(text));
        item.setAlignItems(FlexComponent.Alignment.CENTER);
        item.setSpacing(false);
        item.getStyle().set("gap", "4px");
        return item;
    }

    /**
     * 出席・欠席入力カード
     */
    private VerticalLayout createAttendanceCard() {
        VerticalLayout card = createCardLayout();
        attendanceStatusLabel.getStyle().set("font-weight", "bold");

        Button addPresentBtn = new Button("出席 +1", VaadinIcon.CHECK.create(), e -> {
            presentCount++;
            recalculateAndRender();
        });
        addPresentBtn.addThemeVariants(ButtonVariant.LUMO_SUCCESS);

        Button addAbsentBtn = new Button("欠席 +1", VaadinIcon.CLOSE.create(), e -> {
            absentCount++;
            recalculateAndRender();
        });
        addAbsentBtn.addThemeVariants(ButtonVariant.LUMO_ERROR);

        Button resetBtn = new Button("リセット", e -> {
            presentCount = 0;
            absentCount = 0;
            recalculateAndRender();
        });

        HorizontalLayout buttons = new HorizontalLayout(addPresentBtn, addAbsentBtn, resetBtn);
        card.add(new H3("1. 出席状況の記録"), attendanceStatusLabel, buttons);
        return card;
    }

    /**
     * テスト自己予想入力カード
     */
    private VerticalLayout createExamCard() {
        VerticalLayout card = createCardLayout();

        IntegerField examField = new IntegerField("期末テスト予想得点率（0〜100%）");
        examField.setValue(expectedExamPercent);
        examField.setMin(0);
        examField.setMax(100);
        examField.setStepButtonsVisible(true);
        examField.setValueChangeMode(ValueChangeMode.EAGER); // 入力のたびに即座に反応
        examField.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                expectedExamPercent = Math.max(0, Math.min(100, e.getValue()));
                recalculateAndRender();
            }
        });

        card.add(new H3("2. テストの自己予想"), examField);
        return card;
    }

    /**
     * 課題リスト＆自己評価入力カード
     */
    private VerticalLayout createAssignmentCard() {
        VerticalLayout card = createCardLayout();
        assignmentListLayout.setPadding(false);
        assignmentListLayout.setSpacing(true);

        Button addAssignmentBtn = new Button("＋ 新しい課題を追加", e -> {
            int nextNum = assignments.size() + 1;
            assignments.add(new AssignmentEntry("第" + nextNum + "回課題", 0));
            renderAssignmentList();
            recalculateAndRender();
        });
        addAssignmentBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        renderAssignmentList();
        card.add(new H3("3. 課題の提出状況・自己評価"), assignmentListLayout, addAssignmentBtn);
        return card;
    }

    /**
     * 課題行の再構築
     */
    private void renderAssignmentList() {
        assignmentListLayout.removeAll();
        for (AssignmentEntry entry : assignments) {
            TextField nameField = new TextField();
            nameField.setValue(entry.title);
            nameField.setWidth("200px");
            nameField.addValueChangeListener(e -> entry.title = e.getValue());

            IntegerField percentField = new IntegerField();
            percentField.setValue(entry.selfEvaluatedPercent);
            percentField.setMin(0);
            percentField.setMax(100);
            percentField.setStepButtonsVisible(true);
            percentField.setSuffixComponent(new Span("%"));
            percentField.setValueChangeMode(ValueChangeMode.EAGER);
            percentField.addValueChangeListener(e -> {
                if (e.getValue() != null) {
                    entry.selfEvaluatedPercent = Math.max(0, Math.min(100, e.getValue()));
                    recalculateAndRender();
                }
            });

            Button deleteBtn = new Button(VaadinIcon.TRASH.create(), e -> {
                assignments.remove(entry);
                renderAssignmentList();
                recalculateAndRender();
            });
            deleteBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ERROR);

            HorizontalLayout row = new HorizontalLayout(nameField, percentField, deleteBtn);
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            assignmentListLayout.add(row);
        }
    }

    /**
     * コア計算ロジック＆画面のリアルタイム更新
     */
    private void recalculateAndRender() {
        int maxAllowedAbsences = isExerciseCourse ? 2 : 4;
        int remainingAbsences = maxAllowedAbsences - absentCount;

        attendanceStatusLabel.setText(
            String.format("現在：出席 %d回 / 欠席 %d回（許容上限：%d回まで）",
                presentCount, absentCount, maxAllowedAbsences)
        );

        // 1. 課題平均の計算
        double avgAssignmentRate = assignments.stream()
            .mapToInt(a -> a.selfEvaluatedPercent)
            .average()
            .orElse(0.0);

        // 2. 出席点率（全15回基準で欠席ごとに減点するモデル）
        double attendanceRate = Math.max(0.0, ((15.0 - absentCount) / 15.0) * 100.0);

        // 3. 各項目の獲得見込み点（配点割合を反映）
        double assignmentScore = avgAssignmentRate * (assignmentWeight / 100.0);
        double examScore       = expectedExamPercent * (examWeight / 100.0);
        double attendanceScore = attendanceRate * (attendanceWeight / 100.0);
        double totalScore      = assignmentScore + examScore + attendanceScore;

        // 4. 足切り判定（欠席回数が上限を上回った場合）
        if (absentCount > maxAllowedAbsences) {
            alertBanner.setText(
                String.format("❌ 【単位不可確定】欠席回数（%d回）が上限（%d回）を超過したため、テストや課題の評価に関わらず不可となります。",
                    absentCount, maxAllowedAbsences)
            );
            alertBanner.getStyle()
                .set("background-color", "#fee2e2")
                .set("color", "#991b1b")
                .set("border", "1px solid #f87171");

            totalScoreLabel.setText("見込み点数：0.0 点（足切り不可）");
            breakdownLabel.setText("※欠席超過のため無効");

            // バーをグレーアウト・0幅にする
            assignmentBar.setWidth("0%");
            examBar.setWidth("0%");
            attendanceBar.setWidth("0%");
            return;
        }

        // 5. 足切りセーフ時のアラート判定
        if (remainingAbsences == 0) {
            alertBanner.setText("⚠️ 【危険水域リーチ】あと1回でも欠席すると単位不可が確定します！絶対に出席してください。");
            alertBanner.getStyle()
                .set("background-color", "#fef3c7")
                .set("color", "#92400e")
                .set("border", "1px solid #fbbf24");
        } else if (totalScore < 60.0) {
            alertBanner.setText(
                String.format("📢 単位取得（60点）まであと %.1f 点不足しています。テスト目標や課題の完成度を上げましょう！（残り許容欠席：%d回）",
                    60.0 - totalScore, remainingAbsences)
            );
            alertBanner.getStyle()
                .set("background-color", "#e0f2fe")
                .set("color", "#075985")
                .set("border", "1px solid #38bdf8");
        } else {
            alertBanner.setText(
                String.format("✅ 単位取得圏内です！（60点ラインを +%.1f 点上回っています / 残り許容欠席：%d回）",
                    totalScore - 60.0, remainingAbsences)
            );
            alertBanner.getStyle()
                .set("background-color", "#dcfce7")
                .set("color", "#166534")
                .set("border", "1px solid #4ade80");
        }

        // 6. プログレスバーの幅とラベルを更新
        totalScoreLabel.setText(String.format("見込み合計：%.1f / 100 点", totalScore));
        breakdownLabel.setText(
            String.format("課題: %.1f点 (平均%.0f%%) + テスト: %.1f点 + 出席: %.1f点",
                assignmentScore, avgAssignmentRate, examScore, attendanceScore)
        );

        assignmentBar.setWidth(String.format("%.1f%%", assignmentScore));
        examBar.setWidth(String.format("%.1f%%", examScore));
        attendanceBar.setWidth(String.format("%.1f%%", attendanceScore));
    }

    private VerticalLayout createCardLayout() {
        VerticalLayout card = new VerticalLayout();
        card.setWidthFull();
        card.getStyle()
            .set("border", "1px solid #e5e7eb")
            .set("border-radius", "10px")
            .set("padding", "16px")
            .set("background-color", "#ffffff")
            .set("box-shadow", "0 1px 3px rgba(0,0,0,0.05)");
        return card;
    }
}