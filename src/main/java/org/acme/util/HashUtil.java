package org.acme.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;

/**
 * Утилиты хеширования. Все методы — статические, класс не инстанцируется.
 */
public final class HashUtil {

    private static final String ALGORITHM = "SHA-256";

    /**
     * Общий {@link ObjectMapper} для сериализации канонизированного JSON.
     * {@code ObjectMapper} потокобезопасен и не хранит состояния между вызовами.
     */
    private static final ObjectMapper CANONICAL_MAPPER = new ObjectMapper();

    /** Фабрика узлов для построения канонизированного дерева. */
    private static final JsonNodeFactory NODE_FACTORY = JsonNodeFactory.instance;

    private HashUtil() {
        // utility class
    }

    /**
     * Считает SHA-256 от конкатенации переданных кусков.
     * {@code null}-элементы игнорируются.
     *
     * @param chunks последовательность байтовых фрагментов
     * @return 32-байтовый хеш
     */
    public static byte[] sha256(byte[]... chunks) {
        try {
            MessageDigest md = MessageDigest.getInstance(ALGORITHM);
            for (byte[] chunk : chunks) {
                if (chunk != null) {
                    md.update(chunk);
                }
            }
            return md.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    /**
     * Переводит байты в hex-строку нижнего регистра.
     *
     * @param bytes байты (может быть {@code null})
     * @return hex-строка или {@code null}
     */
    public static String hex(byte[] bytes) {
        return bytes == null ? null : HexFormat.of().formatHex(bytes);
    }

    /**
     * Считает детерминированный SHA-256 от JSON-дерева.
     * Перед хешированием ключи во всех объектах рекурсивно сортируются,
     * поэтому результат не зависит от порядка ключей в исходном JSON.
     * {@code null} хешируется как SHA-256 от пустой строки.
     *
     * @param node JSON-дерево (может быть {@code null})
     * @return 32-байтовый хеш
     */
    public static byte[] sha256CanonicalJson(JsonNode node) {
        if (node == null) {
            return sha256();
        }
        String canonical = canonicalize(node);
        return sha256(canonical.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Сериализует канонизированное дерево в строку.
     *
     * @param node исходное JSON-дерево
     * @return каноническая JSON-строка
     */
    private static String canonicalize(JsonNode node) {
        try {
            return CANONICAL_MAPPER.writeValueAsString(sortKeys(node));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to canonicalize JSON", e);
        }
    }

    /**
     * Рекурсивно сортирует ключи во всех объектах JSON-дерева.
     * Массивы обходятся поэлементно, примитивы возвращаются как есть.
     *
     * @param node исходное JSON-дерево
     * @return новое дерево с отсортированными ключами
     */
    private static JsonNode sortKeys(JsonNode node) {
        if (node.isObject()) {
            List<String> keys = new ArrayList<>();
            node.properties().forEach(entry -> keys.add(entry.getKey()));
            Collections.sort(keys);

            ObjectNode sorted = NODE_FACTORY.objectNode();
            for (String key : keys) {
                sorted.set(key, sortKeys(node.get(key)));
            }
            return sorted;
        }
        if (node.isArray()) {
            ArrayNode array = NODE_FACTORY.arrayNode();
            for (JsonNode item : node) {
                array.add(sortKeys(item));
            }
            return array;
        }
        return node;
    }
}