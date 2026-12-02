package io.github.gsswain.demo.api;

import io.github.gsswain.demo.model.Item;
import io.github.gsswain.demo.proto.ItemMessage;
import io.github.gsswain.demo.service.ItemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/items")
public class ItemController {

  private static final String PROTOBUF_MEDIA_TYPE = "application/x-protobuf";

  private final ItemService itemService;

  public ItemController(ItemService itemService) {
    this.itemService = itemService;
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<Item> createJson(@Valid @RequestBody Item item) {
    return ResponseEntity.status(HttpStatus.CREATED).body(itemService.save(item));
  }

  @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public Item getJson(@PathVariable("id") String id) {
    return itemService
        .findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
  }

  @PostMapping(consumes = PROTOBUF_MEDIA_TYPE, produces = PROTOBUF_MEDIA_TYPE)
  public ResponseEntity<ItemMessage> createProto(@RequestBody ItemMessage request) {
    if (request.getId().isBlank() || request.getName().isBlank() || request.getPriceCents() <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid protobuf item payload");
    }
    Item saved =
        itemService.save(new Item(request.getId(), request.getName(), request.getPriceCents()));
    return ResponseEntity.status(HttpStatus.CREATED).body(toProto(saved));
  }

  @GetMapping(value = "/{id}", produces = PROTOBUF_MEDIA_TYPE)
  public ItemMessage getProto(@PathVariable("id") String id) {
    Item found =
        itemService
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
    return toProto(found);
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable("id") String id) {
    if (!itemService.deleteById(id)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found");
    }
    return ResponseEntity.noContent().build();
  }

  private static ItemMessage toProto(Item item) {
    return ItemMessage.newBuilder()
        .setId(item.id())
        .setName(item.name())
        .setPriceCents(item.priceCents())
        .build();
  }
}
