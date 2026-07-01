package cn.maven.yhy.databases_analysis.dto;

public record CuisineIngredientAvgResponse(
    String cuisine,
    Double averageIngredientCount
) {

}
