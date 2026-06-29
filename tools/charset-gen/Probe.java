import java.nio.charset.Charset;
public class Probe {
  public static void main(String[] a){
    String[] names = {"ISO-8859-10","iso-8859-10","ISO8859_10","x-iso-8859-10",
                      "ISO-8859-11","ISO8859_11","x-iso-8859-11","TIS-620",
                      "ISO-8859-14","ISO8859_14","ISO-8859-16","ISO8859_16","windows-1256","GB18030","GBK","GB2312","Big5","EUC-KR","SJIS"};
    for(String n: names){
      try { Charset c = Charset.forName(n); System.out.println(n+" -> OK canonical="+c.name()); }
      catch(Exception e){ System.out.println(n+" -> UNSUPPORTED"); }
    }
  }
}
