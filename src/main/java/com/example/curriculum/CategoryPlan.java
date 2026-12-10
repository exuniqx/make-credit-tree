package com.example.curriculum;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1シート（1進路カテゴリー）分の全データを保持するクラス
 */
public class CategoryPlan {
    public String sheetName;        // シート名（例: "01_アカデミック・研究"）
    public String title;            // A1: シートタイトル
    public String description;      // A3: 設計方針

    // 上部ダッシュボードの集計値（3行目: I3〜Y3）
    public Map<String, Integer> termCredits = new LinkedHashMap<>(); // 学期別単位数 ("1春" -> 22 等)
    public int totalValidCredits;   // Q3: 卒業算入計
    public int totalAllCredits;     // R3: 総履修計
    public int sougouEnCredits;     // S3: 総合(エン)
    public int sougouJinCredits;    // T3: 総合(人文)
    public int englishCredits;      // U3: 英語
    public int basicCredits;        // V3: 基礎
    public int systemInfoCredits;   // W3: シス情
    public int specializedCredits;  // X3: 専門
    public String judgment;         // Y3: 総合判定 ("合格・要件充足" 等)

    // 科目マスタ全行（6行目〜最終行）
    public List<CourseRecord> allCourses = new ArrayList<>();

    // 履修している科目だけを抽出した便利メソッド
    public List<CourseRecord> getTakenCourses() {
        return allCourses.stream().filter(CourseRecord::isTaken).toList();
    }
}
