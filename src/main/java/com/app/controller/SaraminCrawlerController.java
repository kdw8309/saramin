package com.app.controller;

import com.app.service.SaraminCrawlerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

@RestController
public class SaraminCrawlerController {

    private final SaraminCrawlerService crawlerService;

    @Autowired
    public SaraminCrawlerController(SaraminCrawlerService crawlerService) {
        this.crawlerService = crawlerService;
    }

    /**
     * 사람인 채용공고를 크롤링한 뒤 엑셀 파일을 브라우저로 직접 스트리밍하여 다운로드합니다.
     * 또한, 사용자가 프로젝트 폴더에서 일목요연하게 찾을 수 있도록 프로젝트 내 downloads 폴더에 복사본을 실시간 생성합니다.
     * 파일명 한글 디코딩 에러 방지를 위해 영문명(saramin_jobs_검색어.xlsx)으로 미러링합니다.
     *
     * @param keyword 검색 키워드 (기본값: java)
     * @param limit   최대 수집 공고 개수 (기본값: 10)
     * @return 엑셀 파일 리소스와 다운로드 헤더를 포함한 HTTP 응답 객체
     */
    @GetMapping("/api/crawl")
    public ResponseEntity<Resource> crawlAndDownload(
            @RequestParam(defaultValue = "java") String keyword,
            @RequestParam(defaultValue = "10") int limit) {
        
        File tempFile = null;
        try {
            // 시스템 임시 디렉토리에 엑셀 파일을 임시로 생성합니다.
            tempFile = File.createTempFile("saramin_" + keyword + "_", ".xlsx");
            
            // 크롤링 서비스 호출하여 임시 경로에 엑셀 파일 작성
            crawlerService.runCrawler(keyword, tempFile.getAbsolutePath(), limit);

            // 한글 파일명이 깨지지 않도록 UTF-8 인코딩 및 RFC 5987 표준 포맷 적용
            String encodedFileName = URLEncoder.encode("사람인_채용정보_" + keyword + ".xlsx", StandardCharsets.UTF_8)
                    .replaceAll("\\+", "%20");

            // 임시 파일의 전체 바이트 데이터를 안전하게 메모리로 로드합니다.
            byte[] fileBytes = Files.readAllBytes(tempFile.toPath());
            Resource resource = new ByteArrayResource(fileBytes);

            // 사용자가 프로젝트 디렉토리 내 downloads 폴더에서 원클릭으로 열 수 있도록 복사본을 미러링 저장합니다.
            // 한글 파일명의 URL 디코딩 충돌을 방지하기 위해 파일명은 영문(saramin_jobs_키워드.xlsx)으로 지정합니다.
            try {
                File downloadsDir = new File("downloads");
                if (!downloadsDir.exists()) {
                    downloadsDir.mkdirs(); // downloads 폴더가 존재하지 않으면 자동으로 디렉토리를 생성합니다.
                }
                
                File targetMirrorFile = new File(downloadsDir, "saramin_jobs_" + keyword + ".xlsx");
                Files.copy(tempFile.toPath(), targetMirrorFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                System.out.println(">> [성공] 프로젝트 downloads 폴더에 미러링 저장 완료: " + targetMirrorFile.getAbsolutePath());
            } catch (Exception copyEx) {
                // 이전 엑셀 파일이 켜져 있어서 락이 걸리는 등의 경우에도 웹 다운로드가 성공하도록 개별 예외 처리
                System.err.println("프로젝트 downloads 폴더로 복사 중 에러 발생 (파일 열려있음 등): " + copyEx.getMessage());
            }

            // 바이트 배열로 데이터를 안전하게 반환합니다.
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedFileName)
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .contentLength(fileBytes.length)
                    .body(resource);

        } catch (Exception e) {
            // 에러 발생 시 로그를 남기고 500 에러를 반환
            System.err.println("API 다운로드 처리 중 에러 발생: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(null);
        } finally {
            // 메모리 적재 완료 후 디스크의 임시 물리 파일을 삭제하여 저장공간 낭비를 예방합니다.
            if (tempFile != null && tempFile.exists()) {
                tempFile.delete();
            }
        }
    }
}
