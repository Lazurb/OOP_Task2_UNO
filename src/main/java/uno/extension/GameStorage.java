package uno.extension;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import uno.model.GameContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class GameStorage {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String STATISTIC_DIR = "Statistic";
    private static final DateTimeFormatter FILE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    public static String toJson(GameContext context) {
        return GSON.toJson(context);
    }

    public static GameContext fromJson(String json) {
        return GSON.fromJson(json, GameContext.class);
    }

    public static void saveToFile(GameContext context, Path path) throws IOException {
        Files.writeString(path, toJson(context), StandardCharsets.UTF_8);
    }

    public static GameContext loadFromFile(Path path) throws IOException {
        String json = Files.readString(path, StandardCharsets.UTF_8);
        return fromJson(json);
    }

    public static void saveGameStats(GameStats stats) {
        try {
            Path dirPath = Paths.get(STATISTIC_DIR);
            if (!Files.exists(dirPath)) {
                Files.createDirectories(dirPath);
            }

            String timestamp = LocalDateTime.now().format(FILE_DATE_FORMAT);
            Path filePath = dirPath.resolve("game_" + timestamp + ".json");

            Files.writeString(filePath, GSON.toJson(stats), StandardCharsets.UTF_8);
            System.out.println("Статистика игры сохранена в: " + filePath.toAbsolutePath());
        } catch (IOException e) {
            System.err.println("Не удалось сохранить статистику: " + e.getMessage());
        }
    }
}