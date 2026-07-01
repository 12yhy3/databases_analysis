package cn.maven.yhy.databases_analysis.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DataSetImporter {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int BATCH_SIZE = 1000;

    private static final String DEFAULT_DATASET_DIR = "F:\\databases_analysis\\datasets";
    private static final String DEFAULT_SERVER_URL =
            "jdbc:mysql://localhost:3306/?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false&rewriteBatchedStatements=true";
    private static final String DEFAULT_DB_URL =
            "jdbc:mysql://localhost:3306/dataset_analysis?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false&rewriteBatchedStatements=true";

    public static void main(String[] args) throws Exception {
        ImportOptions options = ImportOptions.from(args);
        new DataSetImporter().importDataset(options);
    }

    private void importDataset(ImportOptions options) throws SQLException, IOException {
        createDatabase(options);
        List<SourceData> sources = List.of(
                readSource(options.datasetDir.resolve("train.json"), "train", true),
                readSource(options.datasetDir.resolve("test.json"), "test", false)
        );

        try (Connection connection = DriverManager.getConnection(options.dbUrl, options.username, options.password)) {
            connection.setAutoCommit(false);
            createTables(connection);
            if (options.clearBeforeImport) {
                clearTables(connection);
            }

            Map<String, Long> sourceIds = upsertDatasetSources(connection, sources);
            Set<String> ingredientNames = collectIngredientNames(sources);
            insertIngredients(connection, ingredientNames);
            Map<String, Long> ingredientIds = loadIngredientIds(connection);
            ImportCount count = insertRecipesAndRelations(connection, sources, sourceIds, ingredientIds);

            connection.commit();
            System.out.printf(
                    "Import finished: sources=%d, recipes=%d, ingredients=%d, recipeIngredients=%d%n",
                    sources.size(), count.recipeCount, ingredientNames.size(), count.relationCount
            );
        }
    }

    private SourceData readSource(Path file, String split, boolean hasCuisine) throws IOException {
        if (!Files.exists(file)) {
            throw new IOException("Dataset file not found: " + file);
        }
        JsonNode root = MAPPER.readTree(file.toFile());
        if (!root.isArray()) {
            throw new IOException("Dataset file must be a JSON array: " + file);
        }
        ArrayNode recipes = (ArrayNode) root;
        System.out.printf("Read %s: records=%d, file=%s%n", split, recipes.size(), file);
        return new SourceData(file, split, hasCuisine, recipes);
    }

    private void createDatabase(ImportOptions options) throws SQLException {
        try (Connection connection = DriverManager.getConnection(options.serverUrl, options.username, options.password);
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE DATABASE IF NOT EXISTS dataset_analysis
                        DEFAULT CHARACTER SET utf8mb4
                        DEFAULT COLLATE utf8mb4_unicode_ci
                    """);
        }
    }

    private void createTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS dataset_source (
                        id BIGINT PRIMARY KEY AUTO_INCREMENT,
                        name VARCHAR(64) NOT NULL,
                        file_path VARCHAR(512) NOT NULL,
                        record_count INT NOT NULL DEFAULT 0,
                        create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                        UNIQUE KEY uk_dataset_source_name (name)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS recipe (
                        id BIGINT PRIMARY KEY,
                        source_id BIGINT NOT NULL,
                        data_split VARCHAR(16) NOT NULL,
                        cuisine VARCHAR(64) NULL,
                        ingredient_count INT NOT NULL,
                        raw_json JSON NOT NULL,
                        create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                        KEY idx_recipe_source_id (source_id),
                        KEY idx_recipe_split (data_split),
                        KEY idx_recipe_cuisine (cuisine),
                        KEY idx_recipe_ingredient_count (ingredient_count)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS ingredient (
                        id BIGINT PRIMARY KEY AUTO_INCREMENT,
                        name VARCHAR(255) NOT NULL,
                        create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        UNIQUE KEY uk_ingredient_name (name)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS recipe_ingredient (
                        recipe_id BIGINT NOT NULL,
                        ingredient_id BIGINT NOT NULL,
                        position_no INT NOT NULL,
                        PRIMARY KEY (recipe_id, ingredient_id),
                        KEY idx_recipe_ingredient_ingredient_id (ingredient_id),
                        CONSTRAINT fk_recipe_ingredient_recipe
                            FOREIGN KEY (recipe_id) REFERENCES recipe(id)
                            ON DELETE CASCADE,
                        CONSTRAINT fk_recipe_ingredient_ingredient
                            FOREIGN KEY (ingredient_id) REFERENCES ingredient(id)
                            ON DELETE CASCADE
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                    """);
        }
    }

    private void clearTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("SET FOREIGN_KEY_CHECKS = 0");
            statement.executeUpdate("TRUNCATE TABLE recipe_ingredient");
            statement.executeUpdate("TRUNCATE TABLE recipe");
            statement.executeUpdate("TRUNCATE TABLE ingredient");
            statement.executeUpdate("TRUNCATE TABLE dataset_source");
            statement.executeUpdate("SET FOREIGN_KEY_CHECKS = 1");
        }
        System.out.println("Cleared old dataset_analysis data.");
    }

    private Map<String, Long> upsertDatasetSources(Connection connection, List<SourceData> sources) throws SQLException {
        String sql = """
                INSERT INTO dataset_source (name, file_path, record_count)
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    file_path = VALUES(file_path),
                    record_count = VALUES(record_count)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (SourceData source : sources) {
                statement.setString(1, source.split);
                statement.setString(2, source.file.toAbsolutePath().toString());
                statement.setInt(3, source.recipes.size());
                statement.addBatch();
            }
            statement.executeBatch();
        }

        Map<String, Long> sourceIds = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT id, name FROM dataset_source")) {
            while (resultSet.next()) {
                sourceIds.put(resultSet.getString("name"), resultSet.getLong("id"));
            }
        }
        return sourceIds;
    }

    private Set<String> collectIngredientNames(List<SourceData> sources) throws IOException {
        Set<String> names = new LinkedHashSet<>();
        for (SourceData source : sources) {
            for (JsonNode recipe : source.recipes) {
                for (JsonNode ingredient : readIngredients(recipe)) {
                    String name = ingredient.asText().trim();
                    if (!name.isEmpty()) {
                        names.add(name);
                    }
                }
            }
        }
        System.out.printf("Collected distinct ingredients: %d%n", names.size());
        return names;
    }

    private void insertIngredients(Connection connection, Set<String> ingredientNames) throws SQLException {
        String sql = "INSERT IGNORE INTO ingredient (name) VALUES (?)";
        int count = 0;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (String ingredientName : ingredientNames) {
                statement.setString(1, ingredientName);
                statement.addBatch();
                count++;
                if (count % BATCH_SIZE == 0) {
                    statement.executeBatch();
                }
            }
            statement.executeBatch();
        }
        System.out.printf("Inserted or reused ingredients: %d%n", ingredientNames.size());
    }

    private Map<String, Long> loadIngredientIds(Connection connection) throws SQLException {
        Map<String, Long> ingredientIds = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT id, name FROM ingredient")) {
            while (resultSet.next()) {
                ingredientIds.put(normalizeIngredientKey(resultSet.getString("name")), resultSet.getLong("id"));
            }
        }
        System.out.printf("Loaded ingredient id map: %d%n", ingredientIds.size());
        return ingredientIds;
    }

    private ImportCount insertRecipesAndRelations(
            Connection connection,
            List<SourceData> sources,
            Map<String, Long> sourceIds,
            Map<String, Long> ingredientIds
    ) throws SQLException, IOException {
        String recipeSql = """
                INSERT INTO recipe (id, source_id, data_split, cuisine, ingredient_count, raw_json)
                VALUES (?, ?, ?, ?, ?, CAST(? AS JSON))
                ON DUPLICATE KEY UPDATE
                    source_id = VALUES(source_id),
                    data_split = VALUES(data_split),
                    cuisine = VALUES(cuisine),
                    ingredient_count = VALUES(ingredient_count),
                    raw_json = VALUES(raw_json)
                """;
        String relationSql = """
                INSERT IGNORE INTO recipe_ingredient (recipe_id, ingredient_id, position_no)
                VALUES (?, ?, ?)
                """;

        int recipeCount = 0;
        int relationCount = 0;
        try (PreparedStatement recipeStatement = connection.prepareStatement(recipeSql);
             PreparedStatement relationStatement = connection.prepareStatement(relationSql)) {
            for (SourceData source : sources) {
                long sourceId = sourceIds.get(source.split);
                for (JsonNode recipe : source.recipes) {
                    long recipeId = recipe.path("id").asLong();
                    ArrayNode ingredients = readIngredients(recipe);

                    recipeStatement.setLong(1, recipeId);
                    recipeStatement.setLong(2, sourceId);
                    recipeStatement.setString(3, source.split);
                    if (source.hasCuisine) {
                        recipeStatement.setString(4, recipe.path("cuisine").asText(null));
                    } else {
                        recipeStatement.setNull(4, java.sql.Types.VARCHAR);
                    }
                    recipeStatement.setInt(5, ingredients.size());
                    recipeStatement.setString(6, MAPPER.writeValueAsString(recipe));
                    recipeStatement.addBatch();
                    recipeCount++;

                    int position = 0;
                    for (JsonNode ingredient : ingredients) {
                        String ingredientName = ingredient.asText().trim();
                        if (ingredientName.isEmpty()) {
                            continue;
                        }
                        long ingredientId = resolveIngredientId(connection, ingredientIds, ingredientName);
                        relationStatement.setLong(1, recipeId);
                        relationStatement.setLong(2, ingredientId);
                        relationStatement.setInt(3, position++);
                        relationStatement.addBatch();
                        relationCount++;
                    }

                    if (recipeCount % BATCH_SIZE == 0) {
                        recipeStatement.executeBatch();
                        relationStatement.executeBatch();
                        System.out.printf("Inserted recipes so far: %d%n", recipeCount);
                    }
                }
            }
            recipeStatement.executeBatch();
            relationStatement.executeBatch();
        }
        return new ImportCount(recipeCount, relationCount);
    }

    private ArrayNode readIngredients(JsonNode recipe) throws IOException {
        JsonNode ingredients = recipe.path("ingredients");
        if (!ingredients.isArray()) {
            throw new IOException("Recipe " + recipe.path("id").asText() + " has invalid ingredients");
        }
        return (ArrayNode) ingredients;
    }

    private String normalizeIngredientKey(String ingredientName) {
        return ingredientName.toLowerCase(Locale.ROOT);
    }

    private long resolveIngredientId(Connection connection, Map<String, Long> ingredientIds, String ingredientName)
            throws SQLException {
        String key = normalizeIngredientKey(ingredientName);
        Long ingredientId = ingredientIds.get(key);
        if (ingredientId != null) {
            return ingredientId;
        }

        try (PreparedStatement statement = connection.prepareStatement("SELECT id FROM ingredient WHERE name = ? LIMIT 1")) {
            statement.setString(1, ingredientName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    long id = resultSet.getLong("id");
                    ingredientIds.put(key, id);
                    return id;
                }
            }
        }
        throw new SQLException("Ingredient id not found: " + ingredientName);
    }

    private record SourceData(Path file, String split, boolean hasCuisine, ArrayNode recipes) {
    }

    private record ImportCount(int recipeCount, int relationCount) {
    }

    private record ImportOptions(
            Path datasetDir,
            String serverUrl,
            String dbUrl,
            String username,
            String password,
            boolean clearBeforeImport
    ) {
        static ImportOptions from(String[] args) {
            Path datasetDir = Path.of(readOption(args, "--dataset-dir", DEFAULT_DATASET_DIR));
            String serverUrl = readEnv("DATASET_DB_SERVER_URL", DEFAULT_SERVER_URL);
            String dbUrl = readEnv("DATASET_DB_URL", DEFAULT_DB_URL);
            String username = readEnv("DATASET_DB_USERNAME", "root");
            String password = readEnv("DATASET_DB_PASSWORD", "root");
            boolean clearBeforeImport = hasFlag(args, "--clear");
            return new ImportOptions(datasetDir, serverUrl, dbUrl, username, password, clearBeforeImport);
        }

        private static String readEnv(String name, String defaultValue) {
            String value = System.getenv(name);
            return value == null || value.isBlank() ? defaultValue : value;
        }

        private static String readOption(String[] args, String name, String defaultValue) {
            for (int i = 0; i < args.length - 1; i++) {
                if (name.equals(args[i])) {
                    return args[i + 1];
                }
            }
            return defaultValue;
        }

        private static boolean hasFlag(String[] args, String name) {
            for (String arg : args) {
                if (name.equals(arg)) {
                    return true;
                }
            }
            return false;
        }
    }
}

