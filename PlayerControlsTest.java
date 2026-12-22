package org.example.homeplay.cinema.legacy;
public class PlayerControlsTest {
  static void check(boolean ok,String what){if(!ok) throw new AssertionError(what);}
  public static void main(String[] args){
    PlayerControls c=new PlayerControls();
    check(c.key(PlayerControls.OK,0)==PlayerControls.TOGGLE,"OK oculto alterna play/pause");
    check(c.key(PlayerControls.DOWN,0)==PlayerControls.SHOW && c.visible && c.selected==0,"baixo mostra configuracoes focadas");
    check(c.key(PlayerControls.OK,0)==PlayerControls.SETTINGS,"OK abre configuracoes quando focada");
    check(c.key(PlayerControls.RIGHT,0)==PlayerControls.SHOW && c.selected==1,"direita seleciona reiniciar com barra aberta");
    check(c.key(PlayerControls.OK,0)==PlayerControls.RESTART,"OK reinicia quando selecionado");
    check(c.key(PlayerControls.UP,0)==PlayerControls.HIDE && !c.visible,"cima oculta barra");
    check(c.key(PlayerControls.RIGHT,0)==10000,"direita avanca 10 segundos");
    check(c.key(PlayerControls.LEFT,0)==-10000,"esquerda volta 10 segundos");
    check(c.key(PlayerControls.RIGHT,1500)==20000,"segurar acelera depois de 1,2 segundo");
    check(c.key(PlayerControls.RIGHT,3500)==40000,"segurar acelera mais depois de 3 segundos");
    check(c.key(PlayerControls.LEFT,6500)==-60000,"segurar acelera em ambas as direcoes");
    c.key(PlayerControls.DOWN,0);c.key(PlayerControls.RIGHT,0);c.key(PlayerControls.DOWN,0);
    check(c.selected==0,"baixo restaura foco em configuracoes");
    check(c.key(PlayerControls.BACK,0)==PlayerControls.HIDE && !c.visible,"voltar fecha barra primeiro");
    check(c.key(PlayerControls.BACK,0)==PlayerControls.LEAVE,"voltar sai quando barra fechada");
    System.out.println("PlayerControlsTest OK");
  }
}
