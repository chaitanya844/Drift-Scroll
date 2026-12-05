import com.gladbox.driftscroll.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
public class ImportCompatibilityTest {
 interface Action {void run() throws Exception;}
 static void rejected(Action a,String message)throws Exception{try{a.run();throw new AssertionError("Accepted invalid input");}catch(IOException e){if(!e.getMessage().contains(message))throw new AssertionError(e);}}
 static void zip(Path p,String[][] parts)throws Exception{try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(p))){for(String[] part:parts){z.putNextEntry(new ZipEntry(part[0]));z.write(part[1].getBytes(StandardCharsets.UTF_8));z.closeEntry();}}}
 public static void main(String[] args)throws Exception{
  rejected(()->SourceText.readForImport(new ByteArrayInputStream("%PDF-1.4".getBytes())),"PDF");
  rejected(()->SourceText.readForImport(new ByteArrayInputStream(new byte[]{80,75,3,4})),"archive");
  rejected(()->SourceText.readForImport(new ByteArrayInputStream(new byte[]{(byte)208,(byte)207,17,(byte)224})),"encrypted");
  if(!ImportCompatibility.needsDirectText("print('你好 😀')")||ImportCompatibility.needsDirectText("print(1)"))throw new AssertionError();
  Path f=Files.createTempFile("compatibility", ".txt");
  try{
   Files.writeString(f,"not a ZIP archive");rejected(()->ExcelBook.read(f.toFile()),"Save As");
   String doc="<w:document xmlns:w='http://purl.oclc.org/ooxml/wordprocessingml/main'><w:body><w:p><w:r><w:t>Strict Word</w:t></w:r></w:p></w:body></w:document>";
   zip(f,new String[][]{{"word/document.xml",doc}});
   rejected(()->ExcelBook.read(f.toFile()),"Word document");
   if(!DocxText.read(f.toFile()).equals("Strict Word\n"))throw new AssertionError();
   String[][] parts={{"xl/workbook.xml","<workbook xmlns:r='http://purl.oclc.org/ooxml/officeDocument/relationships'><sheets><sheet name='Test' r:id='r1'/></sheets></workbook>"},{"xl/_rels/workbook.xml.rels","<Relationships><Relationship Id='r1' Target='./worksheets/sheet1.xml'/></Relationships>"},{"xl/worksheets/sheet1.xml","<worksheet><sheetData><row><c r='XFD1048576'><v>1</v></c></row></sheetData></worksheet>"}};
   zip(f,parts);rejected(()->DocxText.read(f.toFile()),"Excel workbook");
   if(ExcelBook.read(f.toFile()).sheets.get("Test").size()!=1)throw new AssertionError();
   parts[2][1]=parts[2][1].replace("XFD1048576","XFE1048576");zip(f,parts);rejected(()->ExcelBook.read(f.toFile()),"outside Excel limits");
   parts[2][1]="<worksheet><c r='A1' t='s'><v>99</v></c></worksheet>";zip(f,parts);rejected(()->ExcelBook.read(f.toFile()),"Missing shared text");
  }finally{Files.deleteIfExists(f);}
  System.out.println("PASS: wrong-task files, disguised binary documents, corrupt archives, Unicode selection, Strict Office, normalized paths, Excel bounds and invalid text references");
 }
}
