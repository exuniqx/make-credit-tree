package com.example;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

@Route("course-progress")
@PageTitle("科目進捗・単位シミュレーション | Make Credit Tree")
public class CourseProgressView extends VerticalLayout {

    private final ShibauraSyllabusService syllabusService;

    private static class CourseState {
        String courseName;
        String syllabusUrl;
        boolean isExerciseCourse;

        int examWeight;
        int assignmentWeight;
        int quizWeight;
        int attendanceWeight;

        int presentCount = 0;
        int absentCount = 0;
        int expectedExamPercent = 70;
        int expectedQuizPercent = 70;
        final List<AssignmentEntry> assignments = new ArrayList<>();

        CourseState(String courseName, String syllabusUrl, boolean isExerciseCourse,
                    int examWeight, int assignmentWeight, int quizWeight, int attendanceWeight) {
            this.courseName = courseName;
            this.syllabusUrl = syllabusUrl;
            this.isExerciseCourse = isExerciseCourse;
            this.examWeight = examWeight;
            this.assignmentWeight = assignmentWeight;
            this.quizWeight = quizWeight;
            this.attendanceWeight = attendanceWeight;
        }

        @Override
        public String toString() {
            return courseName + (isExerciseCourse ? " [演習]" : " [講義]");
        }
    }

    private static class AssignmentEntry {
        String title;
        int selfEvaluatedPercent;

        AssignmentEntry(String title, int selfEvaluatedPercent) {
            this.title = title;
            this.selfEvaluatedPercent = selfEvaluatedPercent;
        }
    }

    private final List<CourseState> courseList = new ArrayList<>();
    private CourseState currentCourse;

    private final ComboBox<CourseState> myCourseSelector = new ComboBox<>("登録済み科目の切り替え");
    private final H2 courseTitleHeader = new H2();
    private final Span syllabusInfoLabel = new Span();
    private final Anchor syllabusLink = new Anchor("", "公式シラバスを開く ↗");
    private final RadioButtonGroup<String> courseTypeGroup = new RadioButtonGroup<>();

    private final Div alertBanner = new Div();
    private final Span totalScoreLabel = new Span();
    private final Span breakdownLabel = new Span();
    private final Div assignmentBar = new Div();
    private final Div quizBar = new Div();
    private final Div examBar = new Div();
    private final Div attendanceBar = new Div();

    private final Span attendanceStatusLabel = new Span();
    private final VerticalLayout examCard = new VerticalLayout();
    private final IntegerField examField = new IntegerField("試験の予想得点率");
    private final VerticalLayout quizCard = new VerticalLayout();
    private final IntegerField quizField = new IntegerField("小テストの予想得点率");
    private final VerticalLayout assignmentCard = new VerticalLayout();
    private final VerticalLayout assignmentListLayout = new VerticalLayout();

    @Autowired
    public CourseProgressView(ShibauraSyllabusService syllabusService) {
        this.syllabusService = syllabusService;

        setMaxWidth("850px");
        setMargin(true);
        setPadding(true);
        setSpacing(true);

        CourseState sampleMath = new CourseState(
            "線形代数学Ⅰ（サンプル）",
            "https://syllabus.sic.shibaura-it.ac.jp/syllabus/2025/MatrixV003A.html",
            false, 60, 20, 20, 0
        );
        sampleMath.presentCount = 5;
        sampleMath.absentCount = 1;
        sampleMath.assignments.add(new AssignmentEntry("第1回レポート", 80));

        courseList.add(sampleMath);
        currentCourse = sampleMath;

        VerticalLayout searchCard = createSyllabusSearchCard();
        setupMyCourseSelector();

        HorizontalLayout infoRow = new HorizontalLayout();
        infoRow.setAlignItems(FlexComponent.Alignment.CENTER);
        syllabusInfoLabel.getStyle().set("color", "var(--lumo-secondary-text-color)").set("font-weight", "bold");
        syllabusLink.setTarget("_blank");
        syllabusLink.getStyle().set("font-size", "0.9rem");
        infoRow.add(syllabusInfoLabel, syllabusLink);

        courseTypeGroup.setLabel("科目区分（欠席上限ルール）");
        courseTypeGroup.setItems("講義科目（欠席4回までセーフ）", "演習・実験科目（欠席2回までセーフ）");
        courseTypeGroup.addValueChangeListener(e -> {
            if (e.getValue() != null && currentCourse != null) {
                currentCourse.isExerciseCourse = e.getValue().startsWith("演習");
                myCourseSelector.getDataProvider().refreshItem(currentCourse);
                recalculateAndRender();
            }
        });

        setupAlertBanner();
        VerticalLayout progressCard = createProgressCard();

        VerticalLayout attendanceCard = createAttendanceCard();
        setupExamCard();
        setupQuizCard();
        setupAssignmentCard();

        add(searchCard, myCourseSelector, courseTitleHeader, infoRow,
            courseTypeGroup, alertBanner, progressCard,
            attendanceCard, examCard, quizCard, assignmentCard);

        loadCourseIntoUI(currentCourse);
    }

    private VerticalLayout createSyllabusSearchCard() {
        VerticalLayout card = createCardLayout();
        card.getStyle().set("background-color", "#f8fafc").set("border", "1px solid #cbd5e1");

        Span subtitle = new Span("対象：2025年度 芝浦工業大学 システム理工学部 数理科学科（専門科目・学部共通科目）");
        subtitle.getStyle().set("font-size", "0.85rem").set("color", "#475569");

        ComboBox<String> syllabusSearchBox = new ComboBox<>("科目名で検索（またはシラバスURLを直接入力）");
        syllabusSearchBox.setWidthFull();
        syllabusSearchBox.setPlaceholder("例：線形代数学、微分積分学、Java Programming など");
        syllabusSearchBox.setClearButtonVisible(true);
        syllabusSearchBox.setAllowCustomValue(true);

        syllabusSearchBox.setItems(query -> {
            String filter = query.getFilter().orElse("");
            List<String> matches = syllabusService.searchCourseNames(filter);
            return matches.stream()
                .skip(query.getOffset())
                .limit(query.getLimit());
        });

        syllabusSearchBox.addCustomValueSetListener(e -> syllabusSearchBox.setValue(e.getDetail()));

        Button fetchBtn = new Button("シラバスから成績評価割合を自動取得", VaadinIcon.DOWNLOAD_ALT.create(), e -> {
            String target = syllabusSearchBox.getValue();
            if (target == null || target.isBlank()) {
                Notification.show("科目名を選択するか、シラバスURLを入力してください", 3000, Notification.Position.TOP_CENTER)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
                return;
            }

            try {
                ShibauraSyllabusService.SyllabusDetail detail = syllabusService.fetchCourseDetail(target);

                CourseState newCourse = new CourseState(
                    detail.courseName(),
                    detail.syllabusUrl(),
                    detail.isExerciseCourse(),
                    detail.examWeight(),
                    detail.assignmentWeight(),
                    detail.quizWeight(),
                    detail.attendanceWeight()
                );
                if (detail.assignmentWeight() > 0) {
                    newCourse.assignments.add(new AssignmentEntry("第1回課題", 0));
                }

                courseList.add(newCourse);
                myCourseSelector.setItems(courseList);
                myCourseSelector.setValue(newCourse);
                loadCourseIntoUI(newCourse);

                Notification.show(
                    String.format("「%s」を取得しました（%s）", detail.courseName(), detail.rawEvaluationSummary()),
                    4500, Notification.Position.TOP_CENTER
                ).addThemeVariants(NotificationVariant.LUMO_SUCCESS);

            } catch (IllegalArgumentException ex) {
                Notification.show(ex.getMessage(), 4000, Notification.Position.TOP_CENTER)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
            } catch (Exception ex) {
                Notification.show("シラバスの取得に失敗しました（学内制限またはネットワーク状態を確認してください）：" + ex.getMessage(),
                    5000, Notification.Position.TOP_CENTER)
                    .addThemeVariants(NotificationVariant.LUMO_ERROR);
            }
        });
        fetchBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        card.add(new H3("シラバス自動取得（数理科学科・共通科目対応）"), subtitle, syllabusSearchBox, fetchBtn);
        return card;
    }

    private void setupMyCourseSelector() {
        myCourseSelector.setWidthFull();
        myCourseSelector.setItems(courseList);
        myCourseSelector.setValue(currentCourse);
        myCourseSelector.addValueChangeListener(e -> {
            if (e.getValue() != null) {
                currentCourse = e.getValue();
                loadCourseIntoUI(currentCourse);
            }
        });
    }

    private void loadCourseIntoUI(CourseState course) {
        courseTitleHeader.setText(course.courseName + " - 単位取得シミュレーター");
        syllabusInfoLabel.setText(
            String.format("評価割合：試験 %d%% / 課題・レポート %d%% / 小テスト %d%% / 出席・平常点 %d%%",
                course.examWeight, course.assignmentWeight, course.quizWeight, course.attendanceWeight)
        );
        if (course.syllabusUrl != null && !course.syllabusUrl.isBlank()) {
            syllabusLink.setHref(course.syllabusUrl);
            syllabusLink.setVisible(true);
        } else {
            syllabusLink.setVisible(false);
        }

        courseTypeGroup.setValue(
            course.isExerciseCourse ? "演習・実験科目（欠席2回までセーフ）" : "講義科目（欠席4回までセーフ）"
        );

        examCard.setVisible(course.examWeight > 0);
        examField.setLabel(String.format("試験の予想得点率（配点 %d%%）", course.examWeight));
        examField.setValue(course.expectedExamPercent);

        quizCard.setVisible(course.quizWeight > 0);
        quizField.setLabel(String.format("小テストの予想得点率（配点 %d%%）", course.quizWeight));
        quizField.setValue(course.expectedQuizPercent);

        assignmentCard.setVisible(course.assignmentWeight > 0);
        renderAssignmentList();
        recalculateAndRender();
    }

    private void setupAlertBanner() {
        alertBanner.setWidthFull();
        alertBanner.getStyle()
            .set("padding", "12px 16px")
            .set("border-radius", "8px")
            .set("font-weight", "bold")
            .set("box-sizing", "border-box");
    }

    private VerticalLayout createProgressCard() {
        VerticalLayout card = createCardLayout();

        HorizontalLayout header = new HorizontalLayout(totalScoreLabel, breakdownLabel);
        header.setWidthFull();
        header.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        header.setAlignItems(FlexComponent.Alignment.BASELINE);

        totalScoreLabel.getStyle().set("font-size", "1.4rem").set("font-weight", "bold");
        breakdownLabel.getStyle().set("font-size", "0.85rem").set("color", "#555");

        Div barWrapper = new Div();
        barWrapper.setWidthFull();
        barWrapper.getStyle()
            .set("position", "relative")
            .set("height", "32px")
            .set("background-color", "#e9ecef")
            .set("border-radius", "6px")
            .set("overflow", "hidden")
            .set("display", "flex");

        styleSegment(assignmentBar, "#3b82f6");
        styleSegment(quizBar, "#8b5cf6");
        styleSegment(examBar, "#10b981");
        styleSegment(attendanceBar, "#f59e0b");

        Div passLine = new Div();
        passLine.getStyle()
            .set("position", "absolute")
            .set("left", "60%")
            .set("top", "0")
            .set("bottom", "0")
            .set("width", "3px")
            .set("background-color", "#ef4444")
            .set("z-index", "10");

        barWrapper.add(assignmentBar, quizBar, examBar, attendanceBar, passLine);

        HorizontalLayout legend = new HorizontalLayout(
            createLegendItem("#3b82f6", "課題"),
            createLegendItem("#8b5cf6", "小テスト"),
            createLegendItem("#10b981", "試験"),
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
            .set("transition", "width 0.25s ease");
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

    private VerticalLayout createAttendanceCard() {
        VerticalLayout card = createCardLayout();
        attendanceStatusLabel.getStyle().set("font-weight", "bold");

        Button addPresentBtn = new Button("出席 +1", VaadinIcon.CHECK.create(), e -> {
            currentCourse.presentCount++;
            recalculateAndRender();
        });
        addPresentBtn.addThemeVariants(ButtonVariant.LUMO_SUCCESS);

        Button addAbsentBtn = new Button("欠席 +1", VaadinIcon.CLOSE.create(), e -> {
            currentCourse.absentCount++;
            recalculateAndRender();
        });
        addAbsentBtn.addThemeVariants(ButtonVariant.LUMO_ERROR);

        Button resetBtn = new Button("リセット", e -> {
            currentCourse.presentCount = 0;
            currentCourse.absentCount = 0;
            recalculateAndRender();
        });

        card.add(new H3("1. 出席状況の記録"), attendanceStatusLabel,
            new HorizontalLayout(addPresentBtn, addAbsentBtn, resetBtn));
        return card;
    }

    private void setupExamCard() {
        applyCardStyle(examCard);
        examField.setMin(0);
        examField.setMax(100);
        examField.setStepButtonsVisible(true);
        examField.setSuffixComponent(new Span("%"));
        examField.setValueChangeMode(ValueChangeMode.EAGER);
        examField.addValueChangeListener(e -> {
            if (e.getValue() != null && currentCourse != null) {
                currentCourse.expectedExamPercent = Math.max(0, Math.min(100, e.getValue()));
                recalculateAndRender();
            }
        });
        examCard.add(new H3("2. 試験の自己予想"), examField);
    }

    private void setupQuizCard() {
        applyCardStyle(quizCard);
        quizField.setMin(0);
        quizField.setMax(100);
        quizField.setStepButtonsVisible(true);
        quizField.setSuffixComponent(new Span("%"));
        quizField.setValueChangeMode(ValueChangeMode.EAGER);
        quizField.addValueChangeListener(e -> {
            if (e.getValue() != null && currentCourse != null) {
                currentCourse.expectedQuizPercent = Math.max(0, Math.min(100, e.getValue()));
                recalculateAndRender();
            }
        });
        quizCard.add(new H3("3. 小テストの自己予想"), quizField);
    }

    private void setupAssignmentCard() {
        applyCardStyle(assignmentCard);
        assignmentListLayout.setPadding(false);
        assignmentListLayout.setSpacing(true);

        Button addAssignmentBtn = new Button("＋ 新しい課題を追加", e -> {
            int nextNum = currentCourse.assignments.size() + 1;
            currentCourse.assignments.add(new AssignmentEntry("第" + nextNum + "回課題", 0));
            renderAssignmentList();
            recalculateAndRender();
        });
        addAssignmentBtn.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        assignmentCard.add(new H3("4. 課題・レポートの提出状況と自己評価"), assignmentListLayout, addAssignmentBtn);
    }

    private void renderAssignmentList() {
        assignmentListLayout.removeAll();
        if (currentCourse == null) return;

        for (AssignmentEntry entry : currentCourse.assignments) {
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
                currentCourse.assignments.remove(entry);
                renderAssignmentList();
                recalculateAndRender();
            });
            deleteBtn.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_ERROR);

            HorizontalLayout row = new HorizontalLayout(nameField, percentField, deleteBtn);
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            assignmentListLayout.add(row);
        }
    }

    private void recalculateAndRender() {
        if (currentCourse == null) return;

        int maxAllowedAbsences = currentCourse.isExerciseCourse ? 2 : 4;
        int remainingAbsences = maxAllowedAbsences - currentCourse.absentCount;

        attendanceStatusLabel.setText(
            String.format("現在：出席 %d回 / 欠席 %d回（許容上限：%d回まで）",
                currentCourse.presentCount, currentCourse.absentCount, maxAllowedAbsences)
        );

        double avgAssignmentRate = currentCourse.assignments.stream()
            .mapToInt(a -> a.selfEvaluatedPercent)
            .average()
            .orElse(0.0);

        double attendanceRate = Math.max(0.0, ((15.0 - currentCourse.absentCount) / 15.0) * 100.0);

        double assignmentScore = avgAssignmentRate * (currentCourse.assignmentWeight / 100.0);
        double quizScore       = currentCourse.expectedQuizPercent * (currentCourse.quizWeight / 100.0);
        double examScore       = currentCourse.expectedExamPercent * (currentCourse.examWeight / 100.0);
        double attendanceScore = attendanceRate * (currentCourse.attendanceWeight / 100.0);
        double totalScore      = assignmentScore + quizScore + examScore + attendanceScore;

        if (currentCourse.absentCount > maxAllowedAbsences) {
            alertBanner.setText(
                String.format("❌ 【単位不可確定】欠席回数（%d回）が上限（%d回）を超過したため、試験や課題の評価に関わらず不可となります。",
                    currentCourse.absentCount, maxAllowedAbsences)
            );
            alertBanner.getStyle()
                .set("background-color", "#fee2e2")
                .set("color", "#991b1b")
                .set("border", "1px solid #f87171");

            totalScoreLabel.setText("見込み点数：0.0 点（足切り不可）");
            breakdownLabel.setText("※欠席超過のため無効");

            assignmentBar.setWidth("0%");
            quizBar.setWidth("0%");
            examBar.setWidth("0%");
            attendanceBar.setWidth("0%");
            return;
        }

        if (remainingAbsences == 0) {
            alertBanner.setText("⚠️ 【危険水域リーチ】あと1回でも欠席すると単位不可が確定します！絶対に出席してください。");
            alertBanner.getStyle()
                .set("background-color", "#fef3c7")
                .set("color", "#92400e")
                .set("border", "1px solid #fbbf24");
        } else if (totalScore < 60.0) {
            alertBanner.setText(
                String.format("📢 単位取得（60点）まであと %.1f 点不足しています。（残り許容欠席：%d回）",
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

        totalScoreLabel.setText(String.format("見込み合計：%.1f / 100 点", totalScore));
        breakdownLabel.setText(
            String.format("課題:%.1f + 小テスト:%.1f + 試験:%.1f + 出席:%.1f",
                assignmentScore, quizScore, examScore, attendanceScore)
        );

        assignmentBar.setWidth(String.format("%.1f%%", assignmentScore));
        quizBar.setWidth(String.format("%.1f%%", quizScore));
        examBar.setWidth(String.format("%.1f%%", examScore));
        attendanceBar.setWidth(String.format("%.1f%%", attendanceScore));
    }

    private VerticalLayout createCardLayout() {
        VerticalLayout card = new VerticalLayout();
        applyCardStyle(card);
        return card;
    }

    private void applyCardStyle(VerticalLayout card) {
        card.setWidthFull();
        card.getStyle()
            .set("border", "1px solid #e5e7eb")
            .set("border-radius", "10px")
            .set("padding", "16px")
            .set("background-color", "#ffffff")
            .set("box-shadow", "0 1px 3px rgba(0,0,0,0.05)");
    }
}