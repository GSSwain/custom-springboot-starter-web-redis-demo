package io.github.gsswain.demo;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.demo.proto.ItemMessage;
import io.github.gsswain.starters.redis.test.EnableRedisTest;
import io.github.gsswain.starters.web.test.WebIntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

@WebIntegrationTest
@EnableRedisTest(flushBeforeEach = true)
class ItemEndToEndIntegrationTest {

  @LocalServerPort private int port;

  private final HttpClient http2Client =
      HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).build();

  @Test
  void persistsJsonAndProtobufItemsInRedisOverHttp2() throws Exception {
    String baseUrl = "http://localhost:" + port;

    // 1. JSON POST -> GET -> DELETE over HTTP/2 (h2c) backed by Testcontainers Redis
    HttpResponse<String> jsonCreate =
        http2Client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/items"))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(
                    HttpRequest.BodyPublishers.ofString(
                        """
                        {"id":"h2-1","name":"V60 Dripper","priceCents":2900}
                        """))
                .build(),
            HttpResponse.BodyHandlers.ofString());

    assertThat(jsonCreate.statusCode()).isEqualTo(201);
    assertThat(jsonCreate.version()).isEqualTo(HttpClient.Version.HTTP_2);
    assertThat(jsonCreate.body()).contains("V60 Dripper");

    HttpResponse<String> jsonGet =
        http2Client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/items/h2-1"))
                .header("Accept", "application/json")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());

    assertThat(jsonGet.statusCode()).isEqualTo(200);
    assertThat(jsonGet.version()).isEqualTo(HttpClient.Version.HTTP_2);
    assertThat(jsonGet.body()).contains("V60 Dripper");

    // 2. Binary Protobuf POST -> GET over HTTP/2 (h2c) backed by Testcontainers Redis
    ItemMessage protoRequest =
        ItemMessage.newBuilder().setId("proto-1").setName("Aeropress").setPriceCents(3995L).build();

    HttpResponse<byte[]> protoCreate =
        http2Client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/items"))
                .header("Content-Type", "application/x-protobuf")
                .header("Accept", "application/x-protobuf")
                .POST(HttpRequest.BodyPublishers.ofByteArray(protoRequest.toByteArray()))
                .build(),
            HttpResponse.BodyHandlers.ofByteArray());

    assertThat(protoCreate.statusCode()).isEqualTo(201);
    assertThat(protoCreate.version()).isEqualTo(HttpClient.Version.HTTP_2);
    assertThat(ItemMessage.parseFrom(protoCreate.body())).isEqualTo(protoRequest);

    HttpResponse<byte[]> protoGet =
        http2Client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/api/items/proto-1"))
                .header("Accept", "application/x-protobuf")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofByteArray());

    assertThat(protoGet.statusCode()).isEqualTo(200);
    assertThat(ItemMessage.parseFrom(protoGet.body())).isEqualTo(protoRequest);

    // 3. Actuator health (includes Redis health indicator from starter-redis + probes from core)
    HttpResponse<String> health =
        http2Client.send(
            HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health")).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(health.statusCode()).isEqualTo(200);
    assertThat(health.body()).contains("\"status\":\"UP\"");
  }
}
