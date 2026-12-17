package com.example;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ShibauraSyllabusService {

    public record SyllabusCourse(
            String category,
            String code,
            String name,
            int credits,
            String url
    ) {
        public String displayLabel() {
            return String.format("[%s] %s（%d単位 / %s）", code, name, credits, category);
        }
    }

    public record SyllabusDetail(
            String courseName,
            String syllabusUrl,
            boolean isExerciseCourse,
            int examWeight,
            int assignmentWeight,
            int quizWeight,
            int attendanceWeight,
            String rawEvaluationSummary
    ) {}

    private final List<SyllabusCourse> allCourses = new ArrayList<>();
    private final Map<String, SyllabusDetail> detailCache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        ObjectMapper mapper = new ObjectMapper();
        List<String> resourceFiles = List.of(
                "syllabus_courses_2025.json",
                "syllabus_common_2025.json"
        );

        Set<String> seenCodes = new HashSet<>();
        for (String fileName : resourceFiles) {
            ClassPathResource resource = new ClassPathResource(fileName);
            if (!resource.exists()) continue;

            try (InputStream is = resource.getInputStream()) {
                List<SyllabusCourse> loaded = mapper.readValue(is, new TypeReference<>() {});
                for (SyllabusCourse c : loaded) {
                    if (c.code() != null && !c.code().isBlank() && seenCodes.add(c.code())) {
                        allCourses.add(c);
                    }
                }
            } catch (Exception e) {
                System.err.println("Failed to load " + fileName + ": " + e.getMessage());
            }
        }
        System.out.println("✅ Loaded " + allCourses.size() + " SIT syllabus courses.");
    }

    public List<String> searchCourseNames(String filter) {
        String q = (filter == null) ? "" : filter.trim().toLowerCase();
        return allCourses.stream()
                .filter(c -> q.isEmpty()
                        || c.name().toLowerCase().contains(q)
                        || c.code().toLowerCase().contains(q)
                        || c.category().toLowerCase().contains(q))
                .map(SyllabusCourse::displayLabel)
                .collect(Collectors.toList());
    }

    public SyllabusDetail fetchCourseDetail(String target) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("科目名またはシラバスURLを入力してください。");
        }
        String trimmed = target.trim();

        return detailCache.computeIfAbsent(trimmed, key -> {
            // 1. 直接URLが入力された場合
            if (key.startsWith("http://") || key.startsWith("https://")) {
                return scrapeFromUrl(null, key);
            }

            // 2. ドロップダウンの表示ラベル（例: "[30250100] 統計学基礎（1単位 / ...）"）または科目名・コード検索
            SyllabusCourse matched = allCourses.stream()
                    .filter(c -> c.displayLabel().equals(key)
                            || c.code().equalsIgnoreCase(key)
                            || c.name().equalsIgnoreCase(key))
                    .findFirst()
                    .orElseGet(() -> allCourses.stream()
                            .filter(c -> c.name().contains(key) || c.code().contains(key))
                            .findFirst()
                            .orElseThrow(() -> new IllegalArgumentException("該当する科目が見つかりませんでした: " + key)));

            return scrapeFromUrl(matched, matched.url());
        });
    }

    private SyllabusDetail scrapeFromUrl(SyllabusCourse course, String url) {
        String courseName = (course != null) ? course.name() : "取得科目";
        boolean isExercise = courseName.contains("演習") || courseName.contains("実験") || courseName.contains("実習");

        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0")
                    .timeout(5000)
                    .get();

            if (course == null) {
                String title = doc.title();
                if (title != null && !title.isBlank()) {
                    courseName = title.replaceAll("\\s*-\\s*SIT Syllabus.*", "").trim();
                    isExercise = courseName.contains("演習") || courseName.contains("実験") || courseName.contains("実習");
                }
            }

            for (Element tr : doc.select("tr")) {
                String rowText = tr.text();
                if (rowText.contains("Total.") || rowText.startsWith("計")) {
                    List<Integer> percentages = new ArrayList<>();
                    for (Element cell : tr.select("th, td")) {
                        String txt = cell.text().replace("%", "").trim();
                        if (txt.matches("\\d{1,3}")) {
                            percentages.add(Integer.parseInt(txt));
                        }
                    }
                    if (percentages.size() >= 4) {
                        int exam = percentages.get(0);
                        int quiz = percentages.get(1);
                        int assign = percentages.get(2);
                        int attend = percentages.get(3);
                        int sum = exam + quiz + assign + attend;
                        if (sum > 0 && sum <= 100) {
                            assign += (100 - sum);
                            String summary = String.format("試験%d%% / 課題%d%% / 小テスト%d%% / 出席%d%%", exam, assign, quiz, attend);
                            return new SyllabusDetail(courseName, url, isExercise, exam, assign, quiz, attend, summary);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Web fetch fallback for " + courseName + ": " + e.getMessage());
        }

        // 学外ネットワーク等で直接取得できない場合や未記載の場合の標準割合フォールバック
        int exam = isExercise ? 20 : 50;
        int assign = isExercise ? 50 : 25;
        int quiz = isExercise ? 10 : 15;
        int attend = isExercise ? 20 : 10;
        String fallbackSummary = String.format("標準初期値（試験%d%% / 課題%d%% / 小テスト%d%% / 出席%d%%）", exam, assign, quiz, attend);
        return new SyllabusDetail(courseName, url, isExercise, exam, assign, quiz, attend, fallbackSummary);
    }
}