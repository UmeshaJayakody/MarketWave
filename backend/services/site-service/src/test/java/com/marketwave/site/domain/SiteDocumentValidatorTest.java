package com.marketwave.site.domain;

import com.marketwave.commons.core.error.BadRequestException;
import com.marketwave.site.domain.document.SiteDocumentValidator;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SiteDocumentValidatorTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static ObjectNode document(String pagesJson) {
        return (ObjectNode) JSON.readTree("""
                {"schemaVersion":1,
                 "theme":{"primary":"#1D4ED8","accent":"#f59e0b","mode":"light","font":"inter","radius":"md"},
                 "pages":%s, "footer":{"text":"  Toyota Lanka  "}}""".formatted(pagesJson));
    }

    private static ObjectNode home(String blocksJson) {
        return document("[{\"slug\":\"\",\"title\":\"Home\",\"blocks\":" + blocksJson + "}]");
    }

    @SuppressWarnings("unchecked")
    private static List<String> violations(JsonNode document) {
        try {
            SiteDocumentValidator.validate(document);
            return List.of();
        } catch (BadRequestException e) {
            return (List<String>) e.details().get("violations");
        }
    }

    @TestFactory
    Stream<DynamicTest> everyStarterTemplateIsAValidSite() throws IOException {
        Resource[] templates = new PathMatchingResourcePatternResolver().getResources("classpath:templates/*.json");
        assertThat(templates).hasSizeGreaterThanOrEqualTo(5);
        return Arrays.stream(templates).map(resource -> DynamicTest.dynamicTest(resource.getFilename(), () -> {
            try (InputStream in = resource.getInputStream()) {
                JsonNode document = JSON.readTree(in).get("document");
                assertThat(violations(document)).isEmpty();
                // Normalizing a valid document changes nothing: what the editor saves is what renders.
                assertThat(SiteDocumentValidator.validate(SiteDocumentValidator.validate(document)))
                        .isEqualTo(SiteDocumentValidator.validate(document));
            }
        }));
    }

    @Nested
    class Normalization {

        @Test
        void keepsKnownPropsTrimsTextAndLowerCasesColours() {
            ObjectNode valid = home("""
                    [{"id":"hero","type":"HERO","props":{"heading":"  Quality   cars ","align":"center","onClick":"alert(1)"}}]""");

            ObjectNode normalized = SiteDocumentValidator.validate(valid);

            JsonNode props = normalized.at("/pages/0/blocks/0/props");
            assertThat(props.get("heading").stringValue()).isEqualTo("Quality cars");
            assertThat(props.has("onClick")).isFalse();
            assertThat(normalized.at("/theme/primary").stringValue()).isEqualTo("#1d4ed8");
            assertThat(normalized.at("/footer/text").stringValue()).isEqualTo("Toyota Lanka");
            assertThat(normalized.at("/pages/0/showInNav").booleanValue()).isTrue();
        }

        @Test
        void keepsLineBreaksInLongText() {
            ObjectNode valid = home("""
                    [{"id":"t","type":"RICH_TEXT","props":{"body":"First paragraph.\\n\\nSecond."}}]""");
            assertThat(SiteDocumentValidator.validate(valid).at("/pages/0/blocks/0/props/body").stringValue())
                    .isEqualTo("First paragraph.\n\nSecond.");
        }
    }

    @Nested
    class Rejections {

        @Test
        void scriptLinksAndImagesAreRefused() {
            assertThat(violations(home("""
                    [{"id":"cta","type":"CTA","props":{"heading":"Hi","buttonLink":"javascript:alert(1)"}},
                     {"id":"hero","type":"HERO","props":{"heading":"Hi","image":"data:image/png;base64,AAAA"}}]""")))
                    .anySatisfy(v -> assertThat(v).startsWith("pages[0].blocks[0].props.buttonLink"))
                    .anySatisfy(v -> assertThat(v).startsWith("pages[0].blocks[1].props.image"));
        }

        @Test
        void heroBackgroundsAndEyebrowsAreChoices() {
            assertThat(violations(home("""
                    [{"id":"hero","type":"HERO","props":{"heading":"Hi","eyebrow":"Kandy","background":"night"}}]"""))).isEmpty();
            assertThat(violations(home("""
                    [{"id":"hero","type":"HERO","props":{"heading":"Hi","background":"neon"}}]""")))
                    .singleElement().asString().startsWith("pages[0].blocks[0].props.background");
        }

        @Test
        void hankenIsATemplateFont() {
            ObjectNode hanken = (ObjectNode) JSON.readTree(home("[]").toString().replace("\"inter\"", "\"hanken\""));
            assertThat(violations(hanken)).isEmpty();
        }

        @Test
        void protocolRelativeLinksAreNotInternal() {
            assertThat(violations(home("""
                    [{"id":"cta","type":"CTA","props":{"heading":"Hi","buttonLink":"//evil.example"}}]"""))).hasSize(1);
        }

        @Test
        void everyProblemIsReportedWithItsPath() {
            List<String> problems = violations(document("""
                    [{"slug":"","title":"Home","blocks":[
                        {"id":"a","type":"HERO","props":{}},
                        {"id":"a","type":"MARQUEE","props":{}},
                        {"id":"faq","type":"FAQ","props":{"items":[{"question":"Why?"}]}}]},
                     {"slug":"vehicles","title":"Stock"},
                     {"slug":"Bad Slug","title":""}]"""));

            assertThat(problems).contains(
                    "pages[0].blocks[0].props.heading: is required",
                    "pages[0].blocks[1].id: is used by another block",
                    "pages[0].blocks[1].type: is not a known block",
                    "pages[0].blocks[2].props.items[0].answer: is required",
                    "pages[2].title: is required");
            assertThat(problems).anySatisfy(v -> assertThat(v).startsWith("pages[1].slug"));
            assertThat(problems).anySatisfy(v -> assertThat(v).startsWith("pages[2].slug"));
        }

        @Test
        void limitsAreEnforced() {
            String tooManyStats = "[" + String.join(",", java.util.Collections.nCopies(7, "{\"value\":\"1\",\"label\":\"x\"}")) + "]";
            assertThat(violations(home("[{\"id\":\"s\",\"type\":\"STATS\",\"props\":{\"items\":" + tooManyStats + "}}]")))
                    .containsExactly("pages[0].blocks[0].props.items: can have at most 6 entries");
            assertThat(violations(home("[{\"id\":\"f\",\"type\":\"FINANCE_CALCULATOR\",\"props\":{\"interestRate\":99}}]")))
                    .containsExactly("pages[0].blocks[0].props.interestRate: must be a number from 0 to 40");
        }

        @Test
        void featureSwitchesAndAccountPagesAreKept() {
            ObjectNode document = home("[]");
            document.set("features", JSON.readTree("{\"chat\":false,\"prices\":true,\"rockets\":true}"));
            document.set("accounts", JSON.readTree("""
                    {"signIn":{"image":"https://cdn.example/sign-in.jpg","headline":"  Welcome   back ","text":"Hi"},
                     "area":{"welcome":"Your garage"}}"""));
            document.set("emails", JSON.readTree("{\"signOff\":\"The team at Toyota Lanka\"}"));

            ObjectNode normalized = SiteDocumentValidator.validate(document);

            assertThat(normalized.get("features").toString()).isEqualTo("{\"chat\":false,\"prices\":true}");
            assertThat(normalized.at("/accounts/signIn/headline").asString()).isEqualTo("Welcome back");
            assertThat(normalized.at("/accounts/area/welcome").asString()).isEqualTo("Your garage");
            assertThat(normalized.at("/emails/signOff").asString()).isEqualTo("The team at Toyota Lanka");
            assertThat(SiteDocumentValidator.featureOn(normalized, "chat")).isFalse();
            // Left out means on, so older sites keep their features.
            assertThat(SiteDocumentValidator.featureOn(normalized, "accounts")).isTrue();
        }

        @Test
        void accountPagesRefuseScriptImagesAndLongText() {
            ObjectNode document = home("[]");
            document.set("accounts", JSON.readTree("""
                    {"signUp":{"image":"javascript:alert(1)","headline":"%s"}}""".formatted("x".repeat(81))));
            document.set("features", JSON.readTree("{\"chat\":\"no\"}"));

            assertThat(violations(document)).containsExactlyInAnyOrder(
                    "accounts.signUp.image: must be an image address starting with https://",
                    "accounts.signUp.headline: must be at most 80 characters",
                    "features.chat: must be true or false");
        }

        @Test
        void theCustomersPagesAreNotPageSlugs() {
            List<String> problems = violations(document("""
                    [{"slug":"","title":"Home"},{"slug":"login","title":"Sign in"},{"slug":"account","title":"Me"}]"""));
            assertThat(problems).anySatisfy(v -> assertThat(v).startsWith("pages[1].slug"));
            assertThat(problems).anySatisfy(v -> assertThat(v).startsWith("pages[2].slug"));
        }

        @Test
        void aDocumentNeedsAThemeAndAHomePage() {
            assertThatThrownBy(() -> SiteDocumentValidator.validate(JSON.readTree("{\"schemaVersion\":1,\"pages\":[]}")))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("2 problems");
        }
    }
}
