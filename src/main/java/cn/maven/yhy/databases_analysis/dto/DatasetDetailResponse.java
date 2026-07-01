package cn.maven.yhy.databases_analysis.dto;

import cn.maven.yhy.databases_analysis.entity.DatasetSource;

public record DatasetDetailResponse(
        DatasetSource dataset,
        DatasetSummaryResponse summary
) {
}
