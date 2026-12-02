package io.github.gsswain.demo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.gsswain.demo.model.Item;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

class ItemServiceTest {

  private RedisTemplate<String, Object> redisTemplate;
  private ValueOperations<String, Object> valueOps;
  private ItemService itemService;

  @SuppressWarnings("unchecked")
  @BeforeEach
  void setUp() {
    redisTemplate = mock(RedisTemplate.class);
    valueOps = mock(ValueOperations.class);
    when(redisTemplate.opsForValue()).thenReturn(valueOps);
    itemService = new ItemService(redisTemplate, JsonMapper.builder().build());
  }

  @Test
  void saveStoresItemInRedisWithTtl() {
    Item item = new Item("item-1", "Espresso", 450L);

    Item saved = itemService.save(item);

    assertThat(saved).isEqualTo(item);
    verify(valueOps).set("items:item-1", item, Duration.ofMinutes(15));
  }

  @Test
  void saveRejectsNullItem() {
    assertThatThrownBy(() -> itemService.save(null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("item must not be null");
    verifyNoInteractions(redisTemplate);
  }

  @Test
  void findByIdReturnsItemFromDirectValueOrJsonMap() {
    Item item = new Item("item-2", "Latte", 525L);
    when(valueOps.get("items:item-2")).thenReturn(item);
    when(valueOps.get("items:item-map"))
        .thenReturn(Map.of("id", "item-map", "name", "Flat White", "priceCents", 550L));

    assertThat(itemService.findById("item-2")).contains(item);
    assertThat(itemService.findById("item-map")).contains(new Item("item-map", "Flat White", 550L));
  }

  @Test
  void findByIdReturnsEmptyForMissingBlankNullOrWrongType() {
    when(valueOps.get("items:missing")).thenReturn(null);
    when(valueOps.get("items:wrong")).thenReturn("not-an-item");

    assertThat(itemService.findById(null)).isEmpty();
    assertThat(itemService.findById("   ")).isEmpty();
    assertThat(itemService.findById("missing")).isEmpty();
    assertThat(itemService.findById("wrong")).isEmpty();
  }

  @Test
  void deleteByIdHandlesFoundMissingAndBlank() {
    when(redisTemplate.delete("items:item-3")).thenReturn(true);
    when(redisTemplate.delete("items:missing")).thenReturn(false);

    assertThat(itemService.deleteById("item-3")).isTrue();
    assertThat(itemService.deleteById("missing")).isFalse();
    assertThat(itemService.deleteById(null)).isFalse();
    assertThat(itemService.deleteById("  ")).isFalse();
  }
}
