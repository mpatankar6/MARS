/*
 * SyntaxUtilities.java - Utility functions used by syntax colorizing
 * Copyright (C) 1999 Slava Pestov
 *
 * You may use and modify this package for any purpose. Redistribution is
 * permitted, in both source and binary form, provided that this notice
 * remains intact in all source distributions of this package.
 */

   package mars.venus.editors.jeditsyntax;

   import mars.venus.editors.jeditsyntax.tokenmarker.*;
   import mars.Globals;
   import java.awt.Color;

/**
 * Class with several utility functions used by jEdit's syntax colorizing
 * subsystem.
 *
 * @author Slava Pestov
 * @version $Id: SyntaxUtilities.java,v 1.9 1999/12/13 03:40:30 sp Exp $
 */
    public class SyntaxUtilities
   {
/**
    * Returns the default style table. This can be passed to the
    * <code>setStyles()</code> method of <code>SyntaxDocument</code>
    * to use the default syntax styles.
    */
       public static SyntaxStyle[] getDefaultSyntaxStyles()
      {
         SyntaxStyle[] styles = new SyntaxStyle[Token.ID_COUNT];
      
      // SyntaxStyle constructor params: color, italic?, bold?
      // All need to be assigned even if not used by language (no gaps in array)
         styles[Token.NULL]     = new SyntaxStyle(Color.black,false,false);
         styles[Token.COMMENT1] = new SyntaxStyle(new Color(0x00CC33),true,false);//(Color.black,true,false);
         styles[Token.COMMENT2] = new SyntaxStyle(new Color(0x990033),true,false);
         styles[Token.KEYWORD1] = new SyntaxStyle(Color.blue,false,false);//(Color.black,false,true);
         styles[Token.KEYWORD2] = new SyntaxStyle(Color.magenta,false,false);
         styles[Token.KEYWORD3] = new SyntaxStyle(Color.red,false,false);//(new Color(0x009600),false,false);
         styles[Token.LITERAL1] = new SyntaxStyle(new Color(0x00CC33),false,false);//(new Color(0x650099),false,false);
         styles[Token.LITERAL2] = new SyntaxStyle(new Color(0x00CC33),false,false);//(new Color(0x650099),false,true);
         styles[Token.LABEL]    = new SyntaxStyle(Color.black,true,false);//(new Color(0x990033),false,true);
         styles[Token.OPERATOR] = new SyntaxStyle(Color.black,false,true);
         styles[Token.INVALID]  = new SyntaxStyle(Color.red,false,false);
         styles[Token.MACRO_ARG]= new SyntaxStyle(new Color(150, 150,0), false, false);      
         return styles;
      }
   
       public static SyntaxStyle[] getDefaultDarkSyntaxStyles()
      {
         SyntaxStyle[] styles = new SyntaxStyle[Token.ID_COUNT];
         styles[Token.NULL]     = new SyntaxStyle(new Color(0xd4d4d4),false,false);
         styles[Token.COMMENT1] = new SyntaxStyle(new Color(0x6a9955),true,false);
         styles[Token.COMMENT2] = new SyntaxStyle(new Color(0xd16d9e),true,false);
         styles[Token.KEYWORD1] = new SyntaxStyle(new Color(0x569cd6),false,false);
         styles[Token.KEYWORD2] = new SyntaxStyle(new Color(0xc586c0),false,false);
         styles[Token.KEYWORD3] = new SyntaxStyle(new Color(0xe06c75),false,false);
         styles[Token.LITERAL1] = new SyntaxStyle(new Color(0x98c379),false,false);
         styles[Token.LITERAL2] = new SyntaxStyle(new Color(0x98c379),false,false);
         styles[Token.LABEL]    = new SyntaxStyle(new Color(0xd4d4d4),true,false);
         styles[Token.OPERATOR] = new SyntaxStyle(new Color(0xd4d4d4),false,true);
         styles[Token.INVALID]  = new SyntaxStyle(new Color(0xf44747),false,false);
         styles[Token.MACRO_ARG]= new SyntaxStyle(new Color(0xdcdcaa),false,false);
         return styles;
      }
   
   // private members
       private SyntaxUtilities() {}
   }
