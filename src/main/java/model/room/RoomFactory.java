package model.room;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import model.entities.Entity;
import model.entities.EntityFactory;
import model.entities.enemies.Enemy;
import model.entities.player.Player;
import model.utils.Vector2D;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

public final class RoomFactory {

    private static final RoomFactory instance = new RoomFactory();

    private final ObjectMapper objectMapper = JsonMapper.builder()
        .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
        .build();
    private final EntityFactory entityFactory = EntityFactory.getInstance();
    private final Random random = new Random();

    private final List<RoomDefinition> roomDefinitions;
    private final List<WaveDistributionRange> waveDistributionRanges;

    private final String ROOMS_PATH = "factory/rooms.json";
    private final String WAVE_DISTRIBUTION_PATH = "factory/wave-distribution.json";

    public static RoomFactory getInstance() {
        return instance;
    }

    private RoomFactory() {
        this.roomDefinitions = loadRoomDefinitions();
        this.waveDistributionRanges = loadWaveDistributionRanges();
    }

    public Room createRoom(int waveNumber) {
        Difficulty difficulty = pickDifficulty(waveNumber);
        RoomDefinition roomDefinition = pickRoomDefinition(difficulty);

        List<String> layout = roomDefinition.getLayout();
        validateLayout(layout);

        int height = layout.size();
        int width = layout.getFirst().length();

        Player player = null;
        List<Enemy> enemies = new ArrayList<>();
        List<Entity> staticEntities = new ArrayList<>();

        for (int y = 0; y < height; y++) {
            String row = layout.get(y);

            for (int x = 0; x < width; x++) {
                String symbol = String.valueOf(row.charAt(x));

                Entity entity = entityFactory.createEntity(
                        symbol,
                        new Vector2D(x, y)
                );

                if (entity == null) {
                    continue;
                }

                if (entity instanceof Player foundPlayer) {
                    if (player != null) {
                        throw new IllegalStateException("Room contains more than one player");
                    }

                    player = foundPlayer;
                    continue;
                }

                if (entity instanceof Enemy enemy) {
                    enemies.add(enemy);
                    continue;
                }

                staticEntities.add(entity);
            }
        }

        if (player == null) {
            throw new IllegalStateException("Room does not contain player");
        }

        return new Room(width, height, player, enemies, staticEntities);
    }

    private Difficulty pickDifficulty(int waveNumber) {
        WaveDistributionRange matchedRange = waveDistributionRanges.stream()
                .filter(range -> waveNumber >= range.getFromWave() && waveNumber <= range.getToWave())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No distribution range for wave " + waveNumber));

        WaveDistributionRange.Distribution distribution = matchedRange.getDistribution();
        int roll = random.nextInt(100) + 1;

        if (roll <= distribution.getEasy()) {
            return Difficulty.EASY;
        }

        if (roll <= distribution.getEasy() + distribution.getMedium()) {
            return Difficulty.MEDIUM;
        }

        return Difficulty.HARD;
    }

    private RoomDefinition pickRoomDefinition(Difficulty difficulty) {
        List<RoomDefinition> filtered = roomDefinitions.stream()
                .filter(room -> room.getDifficulty() == difficulty)
                .collect(Collectors.toList());

        if (filtered.isEmpty()) {
            throw new IllegalStateException("No rooms for difficulty: " + difficulty);
        }

        return filtered.get(random.nextInt(filtered.size()));
    }

    private List<RoomDefinition> loadRoomDefinitions() {
        try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream(ROOMS_PATH)) {
            if (inputStream == null) {
                throw new IllegalStateException("rooms.json not found");
            }

            return objectMapper.readValue(
                    inputStream,
                    new TypeReference<List<RoomDefinition>>() {}
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to load rooms.json", e);
        }
    }

    private List<WaveDistributionRange> loadWaveDistributionRanges() {
        try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream(WAVE_DISTRIBUTION_PATH)) {
            if (inputStream == null) {
                throw new IllegalStateException("wave-distribution.json not found");
            }

            return objectMapper.readValue(
                    inputStream,
                    new TypeReference<List<WaveDistributionRange>>() {}
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to load wave-distribution.json", e);
        }
    }

    private void validateLayout(List<String> layout) {
        if (layout == null || layout.isEmpty()) {
            throw new IllegalStateException("Room layout is empty");
        }

        int expectedWidth = layout.getFirst().length();

        for (int i = 0; i < layout.size(); i++) {
            String row = layout.get(i);

            if (row == null) {
                throw new IllegalStateException("Room layout row is null at index " + i);
            }

            if (row.length() != expectedWidth) {
                throw new IllegalStateException(
                        "Room layout must be rectangular. Row " + i
                                + " has width " + row.length()
                                + ", expected " + expectedWidth
                );
            }
        }
    }
}