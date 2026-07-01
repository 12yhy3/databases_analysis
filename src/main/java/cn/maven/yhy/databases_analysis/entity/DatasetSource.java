package cn.maven.yhy.databases_analysis.entity;

import java.time.LocalDateTime;

public record DatasetSource(
        Long id,
        String name,
        String filePath,
        Integer recordCount,
        LocalDateTime createTime,
        LocalDateTime updateTime
) {
}
