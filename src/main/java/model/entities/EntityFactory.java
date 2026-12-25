package model.entities;

import model.utils.Vector2D;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.Properties;

public final class EntityFactory {

    private final Properties properties = new Properties();
    private final HashMap<String, Constructor<? extends Entity>> cache = new HashMap<>();

    private static final EntityFactory instance = new EntityFactory();

    private static final double CELL_SIZE = 1.0;
    private static final String ENTITIES_PATH = "factory/entities.properties";

    public static EntityFactory getInstance() {
        return instance;
    }

    public Entity createEntity(String symbol, Vector2D cellPosition) {
        String className = properties.getProperty(symbol + ".class");

        if (className == null) {
            return null;
        }

        double collisionWidth = parseDoubleProperty(symbol + ".collisionWidth");
        double collisionHeight = parseDoubleProperty(symbol + ".collisionHeight");

        Vector2D spawnPosition = buildSpawnPosition(
                cellPosition,
                collisionWidth,
                collisionHeight
        );

        try {
            Constructor<? extends Entity> ctor = cache.computeIfAbsent(className, this::loadConstructor);

            return ctor.newInstance(
                    spawnPosition,
                    collisionWidth,
                    collisionHeight
            );

        } catch (InstantiationException |
                 IllegalAccessException |
                 InvocationTargetException e) {
            throw new RuntimeException("Failed to create entity for symbol: " + symbol, e);
        }
    }

    private EntityFactory() {
        loadProperties();
    }

    private void loadProperties() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(ENTITIES_PATH)) {
            if (in == null) {
                throw new IllegalStateException("entities.properties not found");
            }

            properties.load(in);

        } catch (IOException e) {
            throw new RuntimeException("Failed to load entities.properties", e);
        }
    }

    private double parseDoubleProperty(String key) {
        String rawValue = properties.getProperty(key);

        if (rawValue == null) {
            throw new IllegalStateException("Missing property: " + key);
        }

        try {
            return Double.parseDouble(rawValue);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Invalid double value for property: " + key + " = " + rawValue, e);
        }
    }

    private Vector2D buildSpawnPosition(
            Vector2D cellPosition,
            double collisionWidth,
            double collisionHeight
    ) {
        double offsetX = (CELL_SIZE - collisionWidth) / 2.0;
        double offsetY = (CELL_SIZE - collisionHeight) / 2.0;

        return new Vector2D(
                cellPosition.getX() + offsetX,
                cellPosition.getY() + offsetY
        );
    }

    private Constructor<? extends Entity> loadConstructor(String className) {
        try {
            Class<?> raw = Class.forName(className);

            if (!Entity.class.isAssignableFrom(raw)) {
                throw new IllegalArgumentException("Class does not implement Entity: " + className);
            }

            Class<? extends Entity> clazz = raw.asSubclass(Entity.class);

            return clazz.getDeclaredConstructor(
                    Vector2D.class,
                    double.class,
                    double.class
            );

        } catch (ClassNotFoundException | NoSuchMethodException e) {
            throw new RuntimeException("Failed to load constructor for class: " + className, e);
        }
    }
}