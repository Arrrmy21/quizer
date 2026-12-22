package com.quizer.bot.quiz;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TelegramHtmlTest {

  @Test
  void escapesHtmlSpecialCharacters() {
    assertThat(TelegramHtml.fromMarkdown("a < b && c > d"))
        .isEqualTo("a &lt; b &amp;&amp; c &gt; d");
  }

  @Test
  void rendersInlineFormatting() {
    assertThat(TelegramHtml.fromMarkdown("**bold** and *italic* and `List<T>`"))
        .isEqualTo("<b>bold</b> and <i>italic</i> and <code>List&lt;T&gt;</code>");
  }

  @Test
  void rendersFencedCodeWithLanguage() {
    String md = "```java\nMap<String, Integer> m = new HashMap<>();\n```";

    assertThat(TelegramHtml.fromMarkdown(md))
        .isEqualTo(
            "<pre><code class=\"language-java\">Map&lt;String, Integer&gt; m = new"
                + " HashMap&lt;&gt;();</code></pre>");
  }

  @Test
  void rendersFencedCodeWithoutLanguage() {
    assertThat(TelegramHtml.fromMarkdown("```\nx\n```")).isEqualTo("<pre><code>x</code></pre>");
  }

  @Test
  void separatesParagraphsAndDegradesHeadings() {
    assertThat(TelegramHtml.fromMarkdown("# Title\n\nFirst\nline\n\nSecond"))
        .isEqualTo("<b>Title</b>\n\nFirst\nline\n\nSecond");
  }

  @Test
  void rendersLists() {
    assertThat(TelegramHtml.fromMarkdown("- one\n- two")).isEqualTo("• one\n• two");
    assertThat(TelegramHtml.fromMarkdown("3. a\n4. b")).isEqualTo("3. a\n4. b");
  }

  @Test
  void rendersSafeLinksOnly() {
    assertThat(TelegramHtml.fromMarkdown("[docs](https://example.com?a=1&b=\"2\")"))
        .isEqualTo("<a href=\"https://example.com?a=1&amp;b=&quot;2&quot;\">docs</a>");
    assertThat(TelegramHtml.fromMarkdown("[x](javascript:alert(1))")).isEqualTo("x");
  }

  @Test
  void rawHtmlIsShownAsText() {
    assertThat(TelegramHtml.fromMarkdown("<script>alert(1)</script>"))
        .isEqualTo("&lt;script&gt;alert(1)&lt;/script&gt;");
    assertThat(TelegramHtml.fromMarkdown("use <b>tags</b>"))
        .isEqualTo("use &lt;b&gt;tags&lt;/b&gt;");
  }

  @Test
  void flattensNestedBlockQuotes() {
    assertThat(TelegramHtml.fromMarkdown("> outer\n>\n> > inner"))
        .isEqualTo("<blockquote>outer\n\ninner</blockquote>");
  }

  @Test
  void rendersBlockQuote() {
    assertThat(TelegramHtml.fromMarkdown("> quoted")).isEqualTo("<blockquote>quoted</blockquote>");
  }
}
