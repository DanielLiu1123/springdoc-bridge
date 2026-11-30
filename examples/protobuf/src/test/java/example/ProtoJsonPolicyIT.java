package example;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "springdoc-bridge.protobuf.preserve-proto-field-names=true",
            "springdoc-bridge.protobuf.serialize-enum-as-int=true",
            "springdoc-bridge.protobuf.oneof-behavior=one-of"
        })
class ProtoJsonPolicyIT {
    @LocalServerPort
    int port;

    @Autowired
    JsonMapper mapper;

    @Test
    void documentsAndWritesNumericEnumsAndProtoNames() throws Exception {
        var client = HttpClient.newHttpClient();
        var root = URI.create("http://localhost:" + port);
        var post = HttpRequest.newBuilder(root.resolve("/test/well-known-types/enum-types"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        var response = client.send(post, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(mapper.readTree(response.body()).required("enum_field").isIntegralNumber())
                .isTrue();

        var values = client.send(
                HttpRequest.newBuilder(root.resolve("/test/well-known-types/enum-values"))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(values.body()).isEqualTo("[0,1,2,3]");

        var docs = client.send(
                HttpRequest.newBuilder(root.resolve("/v3/api-docs")).build(), HttpResponse.BodyHandlers.ofString());
        var schemas = mapper.readTree(docs.body()).at("/components/schemas");
        assertThat(schemas.required("wellknown.v1.EnumTypesTest")
                        .at("/properties/enum_field/type")
                        .asString())
                .isEqualTo("integer");
        var groups = schemas.required("user.v1.PatchUserRequest").required("allOf");
        assertThat(groups.size()).isEqualTo(1); // proto3 optional fields have synthetic oneofs
        var choices = groups.get(0).required("oneOf");
        assertThat(choices.size()).isEqualTo(3);
        assertThat(choices.at("/0/required/0").asString()).isEqualTo("contact_email");
        assertThat(choices.at("/1/required/0").asString()).isEqualTo("contact_phone");
        assertThat(choices.at("/2/not/anyOf/0")).isEqualTo(choices.get(0));
        assertThat(choices.at("/2/not/anyOf/1")).isEqualTo(choices.get(1));
        assertThat(schemas.required("wellknown.v1.TestEnum").required("enum").toString())
                .isEqualTo("[0,1,2,3]");
        assertThat(schemas.required("wellknown.v1.TestEnum").required("type").asString())
                .isEqualTo("integer");
    }
}
