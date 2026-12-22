package com.quizer.bot.quiz;

import java.util.ArrayList;
import java.util.List;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.LinkReferenceDefinition;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;

/**
 * Converts CommonMark to the HTML subset Telegram accepts (ADR-0005). Unsupported elements are
 * degraded: headings become bold, lists become bullet lines, raw HTML is shown as text.
 */
public final class TelegramHtml {

  private static final Parser PARSER = Parser.builder().build();

  private TelegramHtml() {}

  public static String fromMarkdown(String markdown) {
    return blocks(PARSER.parse(markdown), "\n\n").strip();
  }

  public static String escape(String text) {
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  private static String escapeAttribute(String text) {
    return escape(text).replace("\"", "&quot;");
  }

  private static String blocks(Node parent, String separator) {
    List<String> parts = new ArrayList<>();
    for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
      if (child instanceof LinkReferenceDefinition) {
        continue;
      }
      parts.add(block(child));
    }
    return String.join(separator, parts);
  }

  private static String block(Node node) {
    return switch (node) {
      case Paragraph p -> inlines(p);
      case Heading h -> "<b>" + inlines(h) + "</b>";
      case FencedCodeBlock code -> {
        String language = code.getInfo() == null ? "" : code.getInfo().strip().split("\\s+")[0];
        String open =
            language.isEmpty()
                ? "<pre><code>"
                : "<pre><code class=\"language-" + escapeAttribute(language) + "\">";
        yield open + escape(stripTrailingNewline(code.getLiteral())) + "</code></pre>";
      }
      case IndentedCodeBlock code ->
          "<pre>" + escape(stripTrailingNewline(code.getLiteral())) + "</pre>";
      case BulletList list -> listItems(list, null);
      case OrderedList list -> listItems(list, list.getMarkerStartNumber());
      // Telegram does not allow nested blockquotes; inner ones are flattened.
      case BlockQuote quote ->
          insideBlockQuote(quote)
              ? blocks(quote, "\n\n")
              : "<blockquote>" + blocks(quote, "\n\n") + "</blockquote>";
      case ThematicBreak ignored -> "———";
      case HtmlBlock html -> escape(html.getLiteral()).strip();
      default -> inlines(node);
    };
  }

  private static boolean insideBlockQuote(Node node) {
    for (Node parent = node.getParent(); parent != null; parent = parent.getParent()) {
      if (parent instanceof BlockQuote) {
        return true;
      }
    }
    return false;
  }

  private static String listItems(Node list, Integer startNumber) {
    List<String> lines = new ArrayList<>();
    int number = startNumber == null ? 1 : startNumber;
    for (Node item = list.getFirstChild(); item != null; item = item.getNext()) {
      if (item instanceof ListItem) {
        String marker = startNumber == null ? "• " : (number++) + ". ";
        lines.add(marker + blocks(item, "\n").replace("\n", "\n   "));
      }
    }
    return String.join("\n", lines);
  }

  private static String inlines(Node parent) {
    StringBuilder out = new StringBuilder();
    for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
      out.append(inline(child));
    }
    return out.toString();
  }

  private static String inline(Node node) {
    return switch (node) {
      case Text text -> escape(text.getLiteral());
      case Code code -> "<code>" + escape(code.getLiteral()) + "</code>";
      case Emphasis emphasis -> "<i>" + inlines(emphasis) + "</i>";
      case StrongEmphasis strong -> "<b>" + inlines(strong) + "</b>";
      case Link link -> {
        String label = inlines(link);
        String destination = link.getDestination();
        // Telegram rejects the whole message for unsupported URL schemes.
        boolean safe = destination.startsWith("https://") || destination.startsWith("http://");
        yield safe ? "<a href=\"" + escapeAttribute(destination) + "\">" + label + "</a>" : label;
      }
      case Image image -> inlines(image);
      case SoftLineBreak ignored -> "\n";
      case HardLineBreak ignored -> "\n";
      case HtmlInline html -> escape(html.getLiteral());
      default -> inlines(node);
    };
  }

  private static String stripTrailingNewline(String literal) {
    return literal.endsWith("\n") ? literal.substring(0, literal.length() - 1) : literal;
  }
}
