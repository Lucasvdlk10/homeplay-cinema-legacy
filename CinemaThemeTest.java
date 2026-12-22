package org.example.homeplay.cinema.legacy;
public class CinemaThemeTest {
 static void check(boolean c,String s){if(!c)throw new AssertionError(s);}
 public static void main(String[] args){
  check(CinemaTheme.contrast(CinemaTheme.WHITE,CinemaTheme.BG)>=7,"branco legível sobre azul escuro");
  check(CinemaTheme.contrast(CinemaTheme.GOLD,CinemaTheme.BG)>=4.5,"dourado legível sobre azul escuro");
  check(CinemaTheme.contrast(CinemaTheme.WHITE,CinemaTheme.BURGUNDY)>=4.5,"branco legível sobre vermelho escuro");
  check(CinemaTheme.contrast(CinemaTheme.BG,CinemaTheme.GOLD)>=7,"foco escuro legível sobre dourado");
  check(CinemaTheme.GOLD!=CinemaTheme.WHITE && CinemaTheme.BURGUNDY!=CinemaTheme.BG,"cores da marca distintas");
  System.out.println("CinemaThemeTest OK");
 }
}
