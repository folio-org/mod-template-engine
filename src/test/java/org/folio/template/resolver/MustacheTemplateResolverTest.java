package org.folio.template.resolver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

class MustacheTemplateResolverTest {

  private static final String SPECIAL_CHARACTERS = "<>&\"'";

  private final MustacheTemplateResolver resolver = new MustacheTemplateResolver();

  private JsonObject render(String header, String body, JsonObject context, String outputFormat) {
    Future<JsonObject> future = resolver.processTemplate(
      new JsonObject().put("header", header).put("body", body), context, outputFormat);
    assertTrue(future.succeeded(),
      () -> "render failed: " + (future.cause() == null ? "" : future.cause().getMessage()));
    return future.result();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"text/html"})
  void htmlOutputEscapesValues(String outputFormat) {
    JsonObject context = new JsonObject().put("val", SPECIAL_CHARACTERS);
    JsonObject result = render("{{val}}", "{{val}} {{{val}}}", context, outputFormat);
    assertEquals("&lt;&gt;&amp;&quot;&#39;", result.getString("header"));
    // triple mustache stays raw (barcode image tokens rely on this)
    assertEquals("&lt;&gt;&amp;&quot;&#39; " + SPECIAL_CHARACTERS, result.getString("body"));
  }

  @Test
  void plainTextOutputDoesNotEscapeValues() {
    JsonObject context = new JsonObject().put("val", SPECIAL_CHARACTERS);
    JsonObject result = render("{{val}}", "{{val}} {{{val}}}", context, "text/plain");
    assertEquals(SPECIAL_CHARACTERS, result.getString("header"));
    assertEquals(SPECIAL_CHARACTERS + " " + SPECIAL_CHARACTERS, result.getString("body"));
  }

  @Test
  void plainTextOutputDoesNotEscapeValuesInsideSections() {
    // Check-out notices group their items as {user, loans:[{item, loan}]}
    JsonObject context = new JsonObject().put("loans", new JsonArray()
      .add(new JsonObject().put("item", new JsonObject().put("title", "Journal of Medicine & Medical Research"))));
    JsonObject result = render("", "Full: {{#loans}}{{item.title}}{{/loans}}", context, "text/plain");
    assertEquals("Full: Journal of Medicine & Medical Research", result.getString("body"));
  }
}
