package mars.venus.ui;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import mars.Globals;
import mars.venus.editors.jeditsyntax.SyntaxStyle;
import mars.venus.editors.jeditsyntax.tokenmarker.Token;

/** Splits a line of MIPS assembly into colored spans. */
public final class MipsSyntax {
   public enum Kind {
      PLAIN, COMMENT, CHARACTER, STRING, LABEL, INSTRUCTION, DIRECTIVE, REGISTER, INVALID, MACRO, NUMBER
   }

   public record Span(int start, int end, Kind kind) {
   }

   private static final Pattern TOKEN = Pattern.compile("""
      (?<comment>#.*)\
      |(?<string>"(?:\\\\.|[^"\\\\])*"?)\
      |(?<character>'(?:\\\\.|[^'\\\\])[^']*')\
      |(?<directive>\\.[A-Za-z_]\\w*)\
      |(?<register>\\$\\w+)\
      |(?<macro>%\\w+)\
      |(?<label>[A-Za-z_][\\w.$]*(?=\\s*:))\
      |(?<number>(?<![\\w.])-?(?:0[xX][0-9a-fA-F]+|\\d+(?:\\.\\d+)?(?:[eE][-+]?\\d+)?))\
      |(?<word>[A-Za-z_][\\w.$]*)""");

   private MipsSyntax() {
   }

   public static List<Span> spans(CharSequence line) {
      List<Span> spans = new ArrayList<>();
      Matcher m = TOKEN.matcher(line);
      while (m.find()) {
         Kind kind;
         if (m.group("comment") != null) {
            kind = Kind.COMMENT;
         }
         else if (m.group("string") instanceof String s) {
            kind = s.length() > 1 && s.endsWith("\"") ? Kind.STRING : Kind.INVALID;
         }
         else if (m.group("character") != null) {
            kind = Kind.CHARACTER;
         }
         else if (m.group("directive") != null) {
            kind = Kind.DIRECTIVE;
         }
         else if (m.group("register") != null) {
            kind = Kind.REGISTER;
         }
         else if (m.group("macro") != null) {
            kind = Kind.MACRO;
         }
         else if (m.group("label") != null) {
            kind = Kind.LABEL;
         }
         else if (m.group("number") != null) {
            kind = Kind.NUMBER;
         }
         else if (Globals.instructionSet != null && Globals.instructionSet.matchOperator(m.group()) != null) {
            kind = Kind.INSTRUCTION;
         }
         else {
            continue;
         }
         spans.add(new Span(m.start(), m.end(), kind));
      }
      return spans;
   }

   public static Color color(Kind kind) {
      Palette p = Theme.get();
      return switch (kind) {
         case PLAIN -> p.text();
         case COMMENT -> p.comment();
         case CHARACTER, STRING -> p.string();
         case LABEL -> p.label();
         case INSTRUCTION -> p.instruction();
         case DIRECTIVE -> p.directive();
         case REGISTER -> p.register();
         case INVALID -> p.error();
         case MACRO -> p.macro();
         case NUMBER -> p.number();
      };
   }
}
