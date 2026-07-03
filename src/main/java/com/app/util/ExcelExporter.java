package com.app.util;

import com.app.dto.JobVacancy;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

@Component
public class ExcelExporter {

    /**
     * 수집된 채용 정보 리스트를 가독성이 개선된 스타일이 적용된 엑셀 파일로 저장합니다.
     *
     * @param jobList  수집 완료된 채용 정보 DTO 리스트
     * @param filePath 저장할 엑셀 파일의 절대 경로
     * @throws IOException 파일 쓰기 중 오류 발생 시 예외 처리
     */
    public void exportToExcel(List<JobVacancy> jobList, String filePath) throws IOException {
        // 1. 엑셀 워크북(파일) 객체 생성 (.xlsx 포맷)
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("사람인 채용 정보");

            // 2. 셀 스타일 및 폰트 설정
            
            // 헤더 영역 스타일 (배경색: 어두운 파란색, 정렬: 가운데 정렬, 테두리: 얇은 테두리)
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex()); // 어두운 파란색 배경색 지정
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER); // 가로 가운데 정렬
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER); // 세로 가운데 정렬
            
            // 헤더 글꼴 설정 (글자 크기: 11pt, 색상: 흰색, 효과: 굵게)
            Font headerFont = workbook.createFont();
            headerFont.setFontHeightInPoints((short) 11);
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex()); // 흰색 글자
            headerStyle.setFont(headerFont);

            // 헤더 테두리선 설정
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderBottom(BorderStyle.MEDIUM); // 아래쪽은 중간 두께선 적용

            // 일반 데이터 행 스타일 (세로 정렬: 가운데, 테두리: 얇은 테두리)
            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            dataStyle.setBorderLeft(BorderStyle.THIN);
            dataStyle.setBorderRight(BorderStyle.THIN);
            dataStyle.setBorderTop(BorderStyle.THIN);
            dataStyle.setBorderBottom(BorderStyle.THIN);

            // 3. 타이틀 헤더 행(Row) 생성
            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(25); // 헤더 행의 높이를 높여 가독성 확보
            
            String[] columns = {"회사명", "공고 제목", "조건", "근무지", "마감일", "상세 주소", "본문내용"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            // 4. 수집 데이터 채워 넣기
            int rowIdx = 1;
            for (JobVacancy job : jobList) {
                Row row = sheet.createRow(rowIdx++);
                row.setHeightInPoints(20); // 일반 행의 높이도 약간 조절

                Cell cell0 = row.createCell(0);
                cell0.setCellValue(job.getCompanyName());
                cell0.setCellStyle(dataStyle);

                Cell cell1 = row.createCell(1);
                cell1.setCellValue(job.getJobTitle());
                cell1.setCellStyle(dataStyle);

                Cell cell2 = row.createCell(2);
                cell2.setCellValue(job.getConditions());
                cell2.setCellStyle(dataStyle);

                Cell cell3 = row.createCell(3);
                cell3.setCellValue(job.getLocation());
                cell3.setCellStyle(dataStyle);

                Cell cell4 = row.createCell(4);
                cell4.setCellValue(job.getDeadline());
                cell4.setCellStyle(dataStyle);

                Cell cell5 = row.createCell(5);
                cell5.setCellValue(job.getDetailUrl());
                cell5.setCellStyle(dataStyle);

                Cell cell6 = row.createCell(6);
                cell6.setCellValue(job.getDescription());
                cell6.setCellStyle(dataStyle);
            }

            // 5. 열 너비 자동 맞춤 설정 (Auto Size Column)
            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
                
                // 한글 등 멀티바이트 문자들의 잘림 방지를 위해 추가적인 여백 너비 제공
                int currentWidth = sheet.getColumnWidth(i);
                
                // 상세 내용 본문 등 아주 긴 텍스트 열이 과도하게 가로로 넓어지는 것을 방지하고자 최대 너비를 20,000(약 70자)으로 제한
                int finalWidth = Math.min(20000, currentWidth + 1024);
                sheet.setColumnWidth(i, finalWidth);
            }

            // 6. 물리적 엑셀 파일 저장 실행
            try (FileOutputStream fileOut = new FileOutputStream(filePath)) {
                workbook.write(fileOut);
            }
        }
    }
}
