package io.github.gsswain.demo.api;

import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.acceptProtobuf;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufBody;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.gsswain.demo.model.Item;
import io.github.gsswain.demo.proto.ItemMessage;
import io.github.gsswain.demo.service.ItemService;
import io.github.gsswain.starters.web.WebProblemDetailAutoConfiguration;
import io.github.gsswain.starters.web.WebProtobufAutoConfiguration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ItemController.class)
@Import({WebProtobufAutoConfiguration.class, WebProblemDetailAutoConfiguration.class})
class ItemControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private ItemService itemService;

  @Test
  void createAndFetchJsonItem() throws Exception {
    Item item = new Item("sku-1", "Coffee Grinder", 8900L);
    when(itemService.save(item)).thenReturn(item);
    when(itemService.findById("sku-1")).thenReturn(Optional.of(item));

    mockMvc
        .perform(
            post("/api/items")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"id":"sku-1","name":"Coffee Grinder","priceCents":8900}
                    """))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value("sku-1"))
        .andExpect(jsonPath("$.name").value("Coffee Grinder"))
        .andExpect(jsonPath("$.priceCents").value(8900));

    mockMvc
        .perform(get("/api/items/sku-1").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Coffee Grinder"));
  }

  @Test
  void returnsProblemDetailOnValidationAndNotFound() throws Exception {
    when(itemService.findById("unknown")).thenReturn(Optional.empty());

    mockMvc
        .perform(
            post("/api/items")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"id":"","name":"","priceCents":-5}
                    """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.timestamp").exists());

    mockMvc
        .perform(get("/api/items/unknown").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  @Test
  void createAndFetchProtobufItem() throws Exception {
    ItemMessage proto =
        ItemMessage.newBuilder().setId("sku-proto").setName("Kettle").setPriceCents(6500L).build();
    Item domain = new Item("sku-proto", "Kettle", 6500L);
    when(itemService.save(any(Item.class))).thenReturn(domain);
    when(itemService.findById("sku-proto")).thenReturn(Optional.of(domain));

    mockMvc
        .perform(post("/api/items").with(protobufBody(proto)))
        .andExpect(status().isCreated())
        .andExpect(protobufEquals(proto));

    mockMvc
        .perform(get("/api/items/sku-proto").with(acceptProtobuf()))
        .andExpect(status().isOk())
        .andExpect(protobufEquals(proto));
  }

  @Test
  void rejectsInvalidProtobufAndHandlesMissingProtoAndDelete() throws Exception {
    ItemMessage badId =
        ItemMessage.newBuilder().setId(" ").setName("Ok").setPriceCents(10L).build();
    ItemMessage badName =
        ItemMessage.newBuilder().setId("id-1").setName(" ").setPriceCents(10L).build();
    ItemMessage badPrice =
        ItemMessage.newBuilder().setId("id-1").setName("Ok").setPriceCents(0L).build();

    mockMvc
        .perform(post("/api/items").with(protobufBody(badId)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(post("/api/items").with(protobufBody(badName)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(post("/api/items").with(protobufBody(badPrice)))
        .andExpect(status().isBadRequest());

    when(itemService.findById("missing")).thenReturn(Optional.empty());
    mockMvc
        .perform(get("/api/items/missing").with(acceptProtobuf()))
        .andExpect(status().isNotFound());

    when(itemService.deleteById("sku-1")).thenReturn(true);
    when(itemService.deleteById("missing")).thenReturn(false);

    mockMvc.perform(delete("/api/items/sku-1")).andExpect(status().isNoContent());
    mockMvc.perform(delete("/api/items/missing")).andExpect(status().isNotFound());
  }
}
