package com.app.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

@Getter
@Builder
@ToString
public class JobVacancy {
    private String companyName;  // 회사명
    private String jobTitle;     // 공고 제목
    private String conditions;   // 지원 조건 (경력/학력)
    private String location;     // 근무지
    private String deadline;     // 마감일
    private String detailUrl;    // 상세 페이지 링크
    private String description;  // 본문 상세 내용
}
