package cn.maven.yhy.databases_analysis.entity;

public record Recipe(
        Long id,
        Long sourceId,
        String dataSplit,
        String cuisine,
        Integer ingredientCount,
        String rawJson
) {
}
