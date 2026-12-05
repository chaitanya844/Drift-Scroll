import com.gladbox.driftscroll.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
public class DocxTextTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  Path f=Files.createTempFile("docx-test",".docx");
  try{
   String xml="<w:document xmlns:w='http://schemas.openxmlformats.org/wordprocessingml/2006/main'><w:body>"
    +"<w:p><w:r><w:t>Hello </w:t></w:r><w:r><w:t>caf&#233; &#128512;</w:t><w:tab/><w:t>tab</w:t><w:br/><w:t>next</w:t></w:r></w:p>"
    +"<w:p/><w:p><w:del><w:r><w:delText>deleted</w:delText></w:r></w:del><w:ins><w:r><w:t>kept</w:t></w:r></w:ins><w:r><w:instrText>IGNORE</w:instrText></w:r></w:p>"
    +"<w:tbl><w:tr><w:tc><w:p><w:r><w:t>cell</w:t></w:r></w:p></w:tc></w:tr></w:tbl></w:body></w:document>";
   write(f,xml);
   check(DocxText.read(f.toFile()).equals("Hello caf\u00e9 \ud83d\ude00\ttab\nnext\n\nkept\ncell\n"));
   write(f,"<!DOCTYPE foo [<!ENTITY a SYSTEM 'file:///missing'>]><foo/>");
   boolean rejected=false;try{DocxText.read(f.toFile());}catch(Exception e){rejected=true;}check(rejected);
   int[] modes={0,1,2,0};boolean[] done={false,false,false,false};
   check(FlowOrder.next(modes,done,0,false)==1);
   check(FlowOrder.next(modes,done,1,false)==2);
   check(FlowOrder.next(modes,done,2,false)==3);
   done[3]=true;check(FlowOrder.next(modes,done,2,false)==0);
   System.out.println("PASS: DOCX runs, Unicode, tabs, breaks, blank paragraphs, table text, revisions, DTD rejection, three-app rotation");
  }finally{Files.deleteIfExists(f);}
 }
 static void write(Path file,String xml)throws Exception{
  try(ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(file))){
   out.putNextEntry(new ZipEntry("word/document.xml"));out.write(xml.getBytes(StandardCharsets.UTF_8));out.closeEntry();
  }
 }
}
