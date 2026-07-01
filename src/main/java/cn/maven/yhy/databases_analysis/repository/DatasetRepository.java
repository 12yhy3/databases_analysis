package cn.maven.yhy.databases_analysis.repository;

import cn.maven.yhy.databases_analysis.dto.*;
import cn.maven.yhy.databases_analysis.entity.DatasetSource;
import cn.maven.yhy.databases_analysis.entity.Recipe;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class DatasetRepository {
    private final JdbcTemplate jdbcTemplate;

    public DatasetRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<DatasetSource> findAllDatasets() {
        return jdbcTemplate.query("""
                SELECT id, name, record_count, create_time, update_time
                FROM dataset_source
                ORDER BY id
                """, (rs, rowNum) -> mapDatasetSource(rs));
    }

    public Optional<DatasetSource> findDatasetById(Long id) {
        List<DatasetSource> datasets = jdbcTemplate.query("""
                SELECT id, name, record_count, create_time, update_time
                FROM dataset_source
                WHERE id = ?
                """, (rs, rowNum) -> mapDatasetSource(rs), id);
        return datasets.stream().findFirst();
    }

    public Optional<Recipe> findRecipeById(Long id) {
        List<Recipe> recipes = jdbcTemplate.query("""
                SELECT id, source_id, data_split, cuisine, ingredient_count, raw_json
                FROM recipe
                WHERE id = ?
                """, (rs, rowNum) -> new Recipe(
                rs.getLong("id"),
                rs.getLong("source_id"),
                rs.getString("data_split"),
                rs.getString("cuisine"),
                rs.getInt("ingredient_count"),
                rs.getString("raw_json")
        ), id);
        return recipes.stream().findFirst();
    }

    public DatasetSummaryResponse getDatasetSummary(DatasetSource dataset) {
        return jdbcTemplate.queryForObject("""
                SELECT
                    COUNT(*) AS recipe_count,
                    COUNT(DISTINCT cuisine) AS cuisine_count,
                    AVG(r.ingredient_count) AS average_ingredient_count,
                    MIN(r.ingredient_count) AS min_ingredient_count,
                    MAX(r.ingredient_count) AS max_ingredient_count,
                    (
                        SELECT COUNT(DISTINCT ri.ingredient_id)
                        FROM recipe r2
                        JOIN recipe_ingredient ri ON r2.id = ri.recipe_id
                        WHERE r2.source_id = ?
                    ) AS ingredient_count
                FROM recipe r
                WHERE r.source_id = ?
                """, (rs, rowNum) -> new DatasetSummaryResponse(
                dataset.id(),
                dataset.name(),
                rs.getLong("recipe_count"),
                rs.getLong("cuisine_count"),
                rs.getLong("ingredient_count"),
                rs.getDouble("average_ingredient_count"),
                rs.getInt("min_ingredient_count"),
                rs.getInt("max_ingredient_count")
        ), dataset.id(), dataset.id());
    }

    public List<CuisineStatResponse> findCuisineStats(Long datasetId, int limit) {
        return jdbcTemplate.query("""
                SELECT cuisine, COUNT(*) AS recipe_count
                FROM recipe
                WHERE source_id = ? AND cuisine IS NOT NULL
                GROUP BY cuisine
                ORDER BY recipe_count DESC, cuisine ASC
                LIMIT ?
                """, (rs, rowNum) -> new CuisineStatResponse(
                rs.getString("cuisine"),
                rs.getLong("recipe_count")
        ), datasetId, limit);
    }

    public List<IngredientStatResponse> findTopIngredients(Long datasetId, int limit) {
        return jdbcTemplate.query("""
                SELECT i.id, i.name, COUNT(*) AS used_count
                FROM recipe r
                JOIN recipe_ingredient ri ON r.id = ri.recipe_id
                JOIN ingredient i ON ri.ingredient_id = i.id
                WHERE r.source_id = ?
                GROUP BY i.id, i.name
                ORDER BY used_count DESC, i.name ASC
                LIMIT ?
                """, (rs, rowNum) -> new IngredientStatResponse(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getLong("used_count")
        ), datasetId, limit);
    }

    public List<IngredientCountStatResponse> findIngredientCountDistribution(Long datasetId) {
        return jdbcTemplate.query("""
                SELECT ingredient_count, COUNT(*) AS recipe_count
                FROM recipe
                WHERE source_id = ?
                GROUP BY ingredient_count
                ORDER BY ingredient_count
                """, (rs, rowNum) -> new IngredientCountStatResponse(
                rs.getInt("ingredient_count"),
                rs.getLong("recipe_count")
        ), datasetId);
    }

    private DatasetSource mapDatasetSource(ResultSet rs) throws SQLException {
        return new DatasetSource(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getInt("record_count"),
                rs.getTimestamp("create_time").toLocalDateTime(),
                rs.getTimestamp("update_time").toLocalDateTime()
        );
    }

    public List<CuisineIngredientAvgResponse> findCuisineIngredientAverage(Long datasetId) {
        return jdbcTemplate.query("""
                SELECT cuisine, AVG(ingredient_count) AS average_ingredient_count
                FROM recipe
                WHERE source_id = ? AND cuisine IS NOT NULL
                GROUP BY cuisine
                ORDER BY average_ingredient_count DESC
                """, (rs, rowNum) -> new CuisineIngredientAvgResponse(
                rs.getString("cuisine"),
                rs.getDouble("average_ingredient_count")
        ), datasetId);
    }
}
