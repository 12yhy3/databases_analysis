package cn.maven.yhy.databases_analysis.dto;

public record IngredientCountStatResponse(
        Integer ingredientCount,
        Long recipeCount
) {
}
