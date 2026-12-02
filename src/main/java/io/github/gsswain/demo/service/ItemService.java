package io.github.gsswain.demo.service;

import io.github.gsswain.demo.model.Item;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ItemService {

  static final String KEY_PREFIX = "items:";
  private static final Duration DEFAULT_TTL = Duration.ofMinutes(15);

  private final RedisTemplate<String, Object> redisTemplate;
  private final JsonMapper jsonMapper;

  public ItemService(RedisTemplate<String, Object> redisTemplate, JsonMapper jsonMapper) {
    this.redisTemplate = redisTemplate;
    this.jsonMapper = jsonMapper;
  }

  public Item save(Item item) {
    if (item == null) {
      throw new IllegalArgumentException("item must not be null");
    }
    redisTemplate.opsForValue().set(keyFor(item.id()), item, DEFAULT_TTL);
    return item;
  }

  public Optional<Item> findById(String id) {
    if (id == null || id.isBlank()) {
      return Optional.empty();
    }
    Object raw = redisTemplate.opsForValue().get(keyFor(id));
    if (raw instanceof Item item) {
      return Optional.of(item);
    }
    if (raw instanceof Map<?, ?>) {
      return Optional.of(jsonMapper.convertValue(raw, Item.class));
    }
    return Optional.empty();
  }

  public boolean deleteById(String id) {
    if (id == null || id.isBlank()) {
      return false;
    }
    return Boolean.TRUE.equals(redisTemplate.delete(keyFor(id)));
  }

  static String keyFor(String id) {
    return KEY_PREFIX + id;
  }
}
