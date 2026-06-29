import java.nio.ByteBuffer;import java.nio.CharBuffer;import java.nio.charset.*;
public class Diff {
  static final char U=  '￿';
  public static void main(String[] a){
    Charset cs=Charset.forName("SJIS");
    Verify.Dbcs d=Verify.Dbcs.of("SJIS");
    int n=0;
    for(int cp=0;cp<=0xFFFF;cp++){
      if(cp>=0xD800&&cp<=0xDFFF)continue;
      byte[] jvm=enc(cs,cp); if(jvm==null||jvm.length>2)continue;
      byte[] kite=d.encode(String.valueOf((char)cp));
      if(!java.util.Arrays.equals(kite,jvm)){
        System.out.printf("cp U+%04X jvm=%s kite=%s%n",cp,hx(jvm),hx(kite));
        if(++n>40)break;
      }
    }
    System.out.println("total shown="+n);
  }
  static byte[] enc(Charset cs,int cp){CharsetEncoder e=cs.newEncoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT);ByteBuffer o=ByteBuffer.allocate(8);if(e.encode(CharBuffer.wrap(new char[]{(char)cp}),o,true).isError())return null;e.flush(o);o.flip();if(!o.hasRemaining())return null;byte[] b=new byte[o.remaining()];o.get(b);return b;}
  static String hx(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format("%02X ",x&0xFF));return s.toString().trim();}
}
