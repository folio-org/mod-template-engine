package org.folio.template.resolver;

import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.Mustache;
import com.github.mustachejava.MustacheException;
import com.github.mustachejava.MustacheFactory;
import io.vertx.core.Future;
import io.vertx.core.json.JsonObject;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.folio.rest.jaxrs.model.Context;
import org.folio.template.util.TemplateEngineHelper;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.util.Map;
import java.util.Optional;

public class MustacheTemplateResolver implements TemplateResolver {

  private static final Logger LOG = LogManager.getLogger("mod-template-engine");
  private final MustacheFactory mustacheFactory;
  private final MustacheFactory plainTextMustacheFactory;

  public MustacheTemplateResolver() {
    mustacheFactory = new DefaultMustacheFactory();
    plainTextMustacheFactory = new PlainTextMustacheFactory();
  }

  @Override
  public Future<JsonObject> processTemplate(JsonObject templateContent, JsonObject context, String outputFormat) {
    LOG.debug("processTemplate:: Processing Template");
    MustacheFactory factory = TemplateEngineHelper.isPlainTextOutput(outputFormat)
      ? plainTextMustacheFactory
      : mustacheFactory;
    JsonObject result = new JsonObject();
    try {
      for (Map.Entry<String, Object> property : templateContent) {
        if (property.getValue() instanceof String) {
          String processedPropertyValue = processTemplateProperty(factory, property.getValue().toString(), context);
          result.put(property.getKey(), processedPropertyValue);
        }
      }
      return Future.succeededFuture(result);
    } catch (Exception e) {
      LOG.warn("Failed to Process Template {}", e.getMessage());
      return Future.failedFuture(e);
    }
  }

  private String processTemplateProperty(MustacheFactory factory, String templateProperty, JsonObject context) {
    LOG.debug("processTemplateProperty:: Processing template property");
    Mustache mustache = factory.compile(new StringReader(templateProperty), null);
    StringWriter writer = new StringWriter();
    Map<String, Object> contextMap = Optional.of(context)
      .map(jsonObject -> jsonObject.mapTo(Context.class))
      .map(Context::getAdditionalProperties)
      .orElse(null);
    mustache.execute(writer, contextMap);
    LOG.info("processTemplateProperty:: Processed template property");
    return writer.toString();
  }

  /** Writes {{token}} values unescaped, as plain text output is sent as is. */
  private static class PlainTextMustacheFactory extends DefaultMustacheFactory {
    @Override
    public void encode(String value, Writer writer) {
      try {
        writer.write(value);
      } catch (IOException e) {
        throw new MustacheException("Failed to write value", e);
      }
    }
  }
}
