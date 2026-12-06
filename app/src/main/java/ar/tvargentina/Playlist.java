package ar.tvargentina;
import java.util.*;
import java.text.Normalizer;
import java.net.URI;
public final class Playlist {
 public static final class Channel {
 public final String name;
 public final List<String> urls=new ArrayList<>();
 Channel(String name){this.name=name;}
 }
 private static final String[] PRIORITY={"Telefe","El Trece","América TV","El Nueve","TV Pública","Net TV","TN","C5N","A24","LN+","Crónica TV","Canal 26"};
 static String norm(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
 static String canonical(String s){
 String n=norm(s).replaceAll("\\([^)]*\\)","").trim().replaceAll("\\s+(hd|sd|fhd|uhd)$","");
 switch(n){
 case "eltrece":case "el trece":case "canal 13 buenos aires":return "El Trece";
 case "america":case "america tv":return "América TV";
 case "canal 9 buenos aires":case "el nueve":case "elnueve":return "El Nueve";
 case "tv publica":case "television publica":return "TV Pública";
 case "todo noticias":case "tn":return "TN";
 case "c5n":return "C5N";
 case "a24":case "america 24":return "A24";
 case "la nacion +":case "la nacion+":case "ln+":return "LN+";
 case "cronica":case "cronica tv":return "Crónica TV";
 case "canal 26":return "Canal 26";
 case "telefe":return "Telefe";
 case "net tv":return "Net TV";
 default:return s.trim();
 }}
 static int priority(String s){for(int i=0;i<PRIORITY.length;i++)if(PRIORITY[i].equals(s))return i;return 100;}
 static List<Channel> parse(String body){
 Map<String,Channel> map=new LinkedHashMap<>();String name=null;
 for(String raw:body.split("\\r?\\n")){
 String line=raw.trim();
 if(line.startsWith("#EXTINF:")){
 int comma=-1;boolean quote=false;
 for(int i=0;i<line.length();i++){char c=line.charAt(i);if(c=='"')quote=!quote;if(c==','&&!quote){comma=i;break;}}
 name=comma<0?null:canonical(line.substring(comma+1));
 }else if(!line.isEmpty()&&!line.startsWith("#")){
 if(name!=null&&!name.isEmpty()&&line.startsWith("https://")){
 try{URI uri=URI.create(line);if(uri.getHost()!=null){
 Channel c=map.get(norm(name));if(c==null){c=new Channel(name);map.put(norm(name),c);}
 if(!c.urls.contains(line))c.urls.add(line);
 }}catch(IllegalArgumentException ignored){}
 }name=null;
 }}
 List<Channel> result=new ArrayList<>(map.values());
 result.sort(Comparator.comparingInt((Channel c)->priority(c.name)).thenComparing(c->norm(c.name)));
 return result;
 }
}