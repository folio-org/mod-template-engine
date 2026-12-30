package org.folio.template.util;

import io.vertx.core.json.JsonObject;
import org.apache.commons.lang3.StringUtils;
import org.folio.rest.jaxrs.model.Attachment;
import org.folio.rest.jaxrs.model.LocalizedTemplatesProperty;
import org.folio.template.client.LocaleConfiguration;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TemplateContextPreProcessorTest {

  @Test
  void contextIsEnrichedWithAdditionalDateTimeTokens() {
    String inputDate = "2019-06-18T14:04:33.205Z";

    LocalizedTemplatesProperty template = new LocalizedTemplatesProperty()
      .withHeader("Test")
      .withBody("{{rootDateTime}}" +
        "{{emptyDateTime}}" +
        "{{blankDateTime}}" +
        "{{nullDateTime}}" +
        "{{loan.dueDateTime}}" +
        "{{loan.enrichableDateTime}}" +
        "{{loan.existingDateTime}}");

    JsonObject inputJson = new JsonObject()
      .put("rootDate", inputDate)
      .put("emptyDate", "")
      .put("blankDate", "   ")
      .putNull("nullDate")
      .put("loan", new JsonObject()
        .put("dueDate", inputDate)
        .put("enrichableDate", inputDate)
        .put("existingDate", inputDate)
        .put("existingDateTime", "unchanged"));

    JsonObject expectedJson = new JsonObject()
      .put("rootDate", inputDate)
      .put("emptyDate", "")
      .put("blankDate", "   ")
      .putNull("nullDate")
      .put("loan", new JsonObject()
        .put("dueDate", inputDate)
        .put("enrichableDate", inputDate)
        .put("existingDate", inputDate)
        .put("existingDateTime", "unchanged")
        .put("dueDateTime", inputDate)
        .put("enrichableDateTime", inputDate))
      .put("rootDateTime", inputDate);

    new TemplateContextPreProcessor(template, inputJson, null).enrichContextWithDateTimes();
    assertEquals(expectedJson, inputJson);
  }

  @Test
  void loanDueDateAndTimeFollowJreTimeZoneRulesForVancouver() {
    // Vancouver stayed at UTC-7 in November 2026. The old rules put this loan on the previous day.
    String dueDate = "2026-12-21T07:30:00Z";
    LocaleConfiguration settings = new LocaleConfiguration("en-GB", "America/Vancouver");
    LocalizedTemplatesProperty template = new LocalizedTemplatesProperty()
      .withHeader("Check out")
      .withBody("{{loan.dueDate}} {{loan.dueDateTime}}");
    JsonObject context = new JsonObject().put("loan", new JsonObject().put("dueDate", dueDate));

    new TemplateContextPreProcessor(template, context, settings).process();

    var localDueDate = Instant.parse(dueDate).atZone(ZoneId.of(settings.getTimeZoneId()));
    JsonObject loan = context.getJsonObject("loan");
    assertEquals(localDueDate.format(DateTimeFormatter.ofPattern("dd/MM/uuuu")), loan.getString("dueDate"));
    assertEquals(localDueDate.format(DateTimeFormatter.ofPattern("dd/MM/uuuu, HH:mm")), loan.getString("dueDateTime"));
  }

  @Test
  void barcodeImageTokensAndAttachmentsAreCreated() {
    LocalizedTemplatesProperty template = new LocalizedTemplatesProperty()
      .withHeader("Barcode: {{item.barcode}}")
      .withBody("Barcode image: {{item.barcodeImage}}");

    JsonObject inputJson = new JsonObject()
      .put("barcode", "00000")
      .put("item", new JsonObject()
        .put("name", "tester")
        .put("barcode", "123456789") // valid, barcodeImage is present in template
        .put("foobarcode", "22222")
        .put("barcoder", "33333"))
      .put("user", new JsonObject()
        .put("barcode", "22222")); // valid, but barcodeImage is NOT present in template

    JsonObject expectedJson = new JsonObject()
      .put("barcode", "00000")
      .put("item", new JsonObject()
        .put("name", "tester")
        .put("barcode", "123456789")
        .put("foobarcode", "22222")
        .put("barcoder", "33333")
        .put("barcodeImage", "<img src='cid:barcode_123456789' alt='barcode_123456789'>"))
      .put("user", new JsonObject()
        .put("barcode", "22222"));

    String expectedAttachmentContentId = "<barcode_123456789>";
    String expectedAttachmentName = "barcode_123456789";
    String expectedAttachmentDisposition = "inline";
    String expectedAttachmentContentType = "image/png";

    TemplateContextPreProcessor processor = new TemplateContextPreProcessor(template, inputJson, null);
    processor.handleBarcodeImageTokens();

    assertEquals(expectedJson, inputJson);

    List<Attachment> attachments = processor.getAttachments();
    assertEquals(1, attachments.size());

    Attachment attachment = attachments.get(0);
    assertEquals(attachment.getContentId(), expectedAttachmentContentId);
    assertEquals(attachment.getContentType(), expectedAttachmentContentType);
    assertEquals(attachment.getDisposition(), expectedAttachmentDisposition);
    assertEquals(attachment.getName(), expectedAttachmentName);
    assertTrue(StringUtils.isNotBlank(attachment.getData()));
    Base64.getDecoder().decode(attachment.getData());
  }

  @Test
  void hridBarcodeImageTokensAndAttachmentsAreCreated() {
    LocalizedTemplatesProperty template = new LocalizedTemplatesProperty()
      .withHeader("Instance HRID: {{item.instanceHrid}}")
      .withBody("HRID barcode image: {{item.instanceHridImage}}");

    JsonObject inputJson = new JsonObject()
      .put("barcode", "00000")
      .put("item", new JsonObject()
        .put("name", "tester")
        .put("instanceHrid", "987654321") // valid, HRID barcodeImage is present in template
        .put("foobarcode", "22222")
        .put("barcoder", "33333"))
      .put("user", new JsonObject()
        .put("barcode", "22222")); // valid, but barcodeImage is NOT present in template

    JsonObject expectedJson = new JsonObject()
      .put("barcode", "00000")
      .put("item", new JsonObject()
        .put("name", "tester")
        .put("instanceHrid", "987654321")
        .put("foobarcode", "22222")
        .put("barcoder", "33333")
        .put("instanceHridImage", "<img src='cid:barcode_987654321' alt='barcode_987654321'>"))
      .put("user", new JsonObject()
        .put("barcode", "22222"));

    String expectedAttachmentContentId = "<barcode_987654321>";
    String expectedAttachmentName = "barcode_987654321";
    String expectedAttachmentDisposition = "inline";
    String expectedAttachmentContentType = "image/png";

    TemplateContextPreProcessor processor = new TemplateContextPreProcessor(template, inputJson, null);
    processor.handleBarcodeImageTokens();

    assertEquals(expectedJson, inputJson);

    List<Attachment> attachments = processor.getAttachments();
    assertEquals(1, attachments.size());

    Attachment attachment = attachments.get(0);
    assertEquals(attachment.getContentId(), expectedAttachmentContentId);
    assertEquals(attachment.getContentType(), expectedAttachmentContentType);
    assertEquals(attachment.getDisposition(), expectedAttachmentDisposition);
    assertEquals(attachment.getName(), expectedAttachmentName);
    assertTrue(StringUtils.isNotBlank(attachment.getData()));
    Base64.getDecoder().decode(attachment.getData());
  }

  @Test
  void duplicateTokensDoNotProduceDuplicateAttachments() {
    LocalizedTemplatesProperty template = new LocalizedTemplatesProperty()
      .withHeader("Barcode: {{item.barcode}}")
      .withBody("Barcode image: {{item.barcodeImage}} " +
        "Duplicate barcode: {{item.barcode}} " +
        "Duplicate barcode image: {{item.barcodeImage}}");

    JsonObject inputJson = new JsonObject()
      .put("item", new JsonObject()
        .put("barcode", "11111"));

    JsonObject expectedJson = new JsonObject()
      .put("item", new JsonObject()
        .put("barcode", "11111")
        .put("barcodeImage", "<img src='cid:barcode_11111' alt='barcode_11111'>"));

    TemplateContextPreProcessor processor = new TemplateContextPreProcessor(template, inputJson, null);
    processor.handleBarcodeImageTokens();

    assertEquals(expectedJson, inputJson);
    assertEquals(1, processor.getAttachments().size());
  }

  @Test
  void noNewTokensOrAttachmentsAreCreatedWhenImageTokenIsNotInTemplate() {
    LocalizedTemplatesProperty template = new LocalizedTemplatesProperty()
      .withHeader("User name: {{user.name}}")
      .withBody("User barcode: {{user.barcode}}");

    JsonObject inputJson = new JsonObject()
      .put("user", new JsonObject()
        .put("name", "Tester")
        .put("barcode", "11111"));

    JsonObject expectedJson = new JsonObject()
      .put("user", new JsonObject()
        .put("name", "Tester")
        .put("barcode", "11111"));

    TemplateContextPreProcessor processor = new TemplateContextPreProcessor(template, inputJson, null);
    processor.handleBarcodeImageTokens();

    assertEquals(expectedJson, inputJson);
    assertTrue(processor.getAttachments().isEmpty());
  }

}
