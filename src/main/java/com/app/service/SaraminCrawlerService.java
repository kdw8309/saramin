package com.app.service;

import com.app.dto.JobVacancy;
import com.app.util.ExcelExporter;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class SaraminCrawlerService {

    private final ExcelExporter excelExporter;

    @Autowired
    public SaraminCrawlerService(ExcelExporter excelExporter) {
        this.excelExporter = excelExporter;
    }

    /**
     * 지정된 검색어로 사람인 구직 사이트를 크롤링하고 결과를 엑셀 파일로 저장합니다.
     *
     * @param searchWord 검색 키워드 (예: java, 스프링)
     * @param excelPath  저장할 엑셀 파일의 절대 경로
     * @param limit      동적으로 전달받은 최대 수집 공고 개수
     */
    public void runCrawler(String searchWord, String excelPath, int limit) {
        List<JobVacancy> jobList = new ArrayList<>();
        
        // 1단계: 사람인 검색 결과 첫 페이지 주소 생성
        String url = "https://www.saramin.co.kr/zf_user/search/recruit?searchword=" + searchWord;
        
        try {
            // JSoup을 사용해 검색 결과 HTML 문서 요청 (차단 방지를 위해 웹 브라우저의 User-Agent 설정)
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .timeout(5000)
                    .get();

            // 공고 목록 요소들 추출
            Elements items = doc.select("div.item_recruit");
            
            // 전달받은 limit 값을 기준으로 수집 개수 제한을 설정합니다.
            int collectLimit = limit;
            int currentCount = 0;
            
            for (Element item : items) {
                // 수집 제한 개수에 도달하면 순회를 멈춤
                if (currentCount >= collectLimit) {
                    System.out.println(">> 최대 수집 제한(" + collectLimit + "개)에 도달하여 수집을 조기 종료합니다.");
                    break;
                }
                
                // 회사명 추출
                String companyName = item.select("strong.corp_name a").text().trim();
                
                // 공고 제목 및 상세 페이지 상대 링크 추출
                Element titleEl = item.select("h2.job_tit a").first();
                String jobTitle = titleEl != null ? titleEl.text().trim() : "";
                
                String detailUrl = "";
                if (titleEl != null) {
                    String relativeUrl = titleEl.attr("href");
                    // 절대 경로 형식으로 주소 조립
                    if (relativeUrl.startsWith("/")) {
                        detailUrl = "https://www.saramin.co.kr" + relativeUrl;
                    } else {
                        detailUrl = relativeUrl;
                    }
                }
                
                // 근무 조건 추출 (경력, 학력 등)
                String conditions = item.select("div.job_condition").text().trim();
                
                // 근무지 추출 (근무 조건의 첫 번째 항목 사용)
                String location = "";
                Elements conds = item.select("div.job_condition span");
                if (!conds.isEmpty()) {
                    location = conds.get(0).text().trim();
                }
                
                // 마감일 추출
                String deadline = item.select("div.job_date span.date").text().trim();
                
                // 상세 페이지 본문 수집 (기본값 설정)
                String description = "[본문 없음]";
                
                // 상세 링크가 존재할 경우 개별 상세 페이지로 접속 시도
                if (!detailUrl.isEmpty()) {
                    try {
                        // IP 차단 및 웹 서버 과부하 방지를 위해 요청 간 1.5초(1500ms) 대기
                        Thread.sleep(1500);
                        
                        // 상세 페이지 HTML 문서 요청
                        Document detailDoc = Jsoup.connect(detailUrl)
                                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                                .timeout(5000)
                                .get();
                        
                        // 1순위: 일반적인 상세 정보 레이아웃 컨테이너 탐색
                        Element detailContainer = detailDoc.select("div.wrap_recruit_view").first();
                        if (detailContainer == null) {
                            detailContainer = detailDoc.select("div.job_detail").first();
                        }
                        if (detailContainer == null) {
                            detailContainer = detailDoc.select("div.recruit_view").first();
                        }
                        
                        // 2순위: 상세 모집요강이 iframe 형태로 들어있는 경우의 동적 대응
                        Element iframe = detailDoc.select("iframe[name=iframe_content]").first();
                        if (iframe == null) {
                            iframe = detailDoc.select("iframe#iframe_content_id").first();
                        }
                        
                        if (iframe != null) {
                            String iframeSrc = iframe.attr("src");
                            if (!iframeSrc.isEmpty()) {
                                // iframe 주소가 상대경로일 경우 절대경로로 주소 재조립
                                if (iframeSrc.startsWith("/")) {
                                    iframeSrc = "https://www.saramin.co.kr" + iframeSrc;
                                }
                                
                                // iframe 내부 주소로 다시 요청을 보내 본문 내용 추출
                                Document iframeDoc = Jsoup.connect(iframeSrc)
                                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                                        .timeout(3000)
                                        .get();
                                description = iframeDoc.body().text().trim();
                            }
                        } else if (detailContainer != null) {
                            description = detailContainer.text().trim();
                        } else {
                            // 특정 셀렉터에 매칭되지 않으면 페이지 바디 전체 텍스트 수집
                            description = detailDoc.body().text().trim();
                        }
                        
                        // 엑셀 셀 크기 제한(최대 32,767자)을 고려하여 초과된 텍스트는 잘라냄
                        if (description.length() > 30000) {
                            description = description.substring(0, 30000) + "... [글자수 초과로 일부 요약]";
                        }
                        
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        description = "[크롤링 지연 대기 중 인터럽트 발생]";
                        System.err.println("대기 스레드 인터럽트 에러: " + e.getMessage());
                    } catch (Exception e) {
                        // 개별 공고 수집 오류가 전체 크롤링의 중단으로 이어지지 않도록 예외 처리
                        description = "[상세 본문 수집 실패: " + e.getMessage() + "]";
                        System.err.println("상세 페이지 크롤링 실패 URL: " + detailUrl + " (사유: " + e.getMessage() + ")");
                    }
                }
                
                // 수집된 데이터를 바탕으로 JobVacancy DTO 객체 생성
                JobVacancy vacancy = JobVacancy.builder()
                        .companyName(companyName)
                        .jobTitle(jobTitle)
                        .conditions(conditions)
                        .location(location)
                        .deadline(deadline)
                        .detailUrl(detailUrl)
                        .description(description)
                        .build();
                        
                jobList.add(vacancy);
                currentCount++;
                System.out.println(">> 수집 완료 (" + currentCount + "/" + collectLimit + "): " + companyName + " - " + jobTitle);
            }
            
            // 수집된 채용 정보가 전혀 없을 경우 로컬 테스트용 가상(Mock) 데이터 생성
            if (jobList.isEmpty()) {
                jobList.add(JobVacancy.builder()
                        .companyName("(주)샘플테스트")
                        .jobTitle("스프링 부트 백엔드 개발자 구인")
                        .conditions("경력무관 / 대졸이상")
                        .location("서울 강남구")
                        .deadline("상시채용")
                        .detailUrl("https://www.saramin.co.kr/zf_user/jobs/relay/view?rec_idx=12345")
                        .description("이 데이터는 실제 검색 결과가 없을 때 제공되는 샘플 채용정보 본문입니다.")
                        .build());
            }

            // Apache POI 엑셀 변환기를 사용해 파일 저장 실행
            excelExporter.exportToExcel(jobList, excelPath);
            System.out.println(">> [성공] 크롤링 완료 및 엑셀 파일 저장 경로: " + excelPath + " (총 " + jobList.size() + "건)");
            
        } catch (IOException e) {
            System.err.println("사람인 목록 페이지 접근 실패: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
