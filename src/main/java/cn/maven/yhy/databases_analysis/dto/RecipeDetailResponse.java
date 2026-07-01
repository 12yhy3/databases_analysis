package cn.maven.yhy.databases_analysis.dto;

public record RecipeDetailResponse(
        Long id,
        Long sourceId,
        String dataSplit,
        String cuisine,
        Integer ingredientCount,
        Object rawData
) {
}
