import com.gladbox.driftscroll.ExcelBook;
import java.nio.file.*;
import java.util.zip.*;
public class ExcelBookTest {
 public static void main(String[] args)throws Exception{
  for (var encoding : new java.nio.charset.Charset[]{java.nio.charset.StandardCharsets.UTF_8, java.nio.charset.StandardCharsets.UTF_16LE, java.nio.charset.StandardCharsets.UTF_16BE}) {
   String valid="<sheet><v>hello &amp; world</v></sheet>";
   if(!ExcelBook.checkedXml(valid.getBytes(encoding)).equals(valid)) throw new AssertionError("XML encoding");
   for(String bad:new String[]{"<!DOCTYPE sheet [<!ENTITY x 'expanded'>]><sheet>&x;</sheet>","<!DOCTYPE sheet SYSTEM 'file:///missing'><sheet/>"}) {
    boolean rejected=false;
    try{ExcelBook.checkedXml(bad.getBytes(encoding));}catch(java.io.IOException expected){rejected=true;}
    if(!rejected)throw new AssertionError("DTD accepted");
   }
  }
  Path p=Files.createTempFile("excel-test",".xlsx");
  try{
   try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(p))){
    String[][] parts={
     {"xl/workbook.xml","<workbook xmlns:r='http://schemas.openxmlformats.org/officeDocument/2006/relationships'><sheets><sheet name='Test' r:id='r1'/></sheets></workbook>"},
     {"xl/_rels/workbook.xml.rels","<Relationships><Relationship Id='r1' Target='worksheets/sheet1.xml'/></Relationships>"},
     {"xl/sharedStrings.xml","<sst><si><t>=literal</t></si></sst>"},
     {"xl/worksheets/sheet1.xml","<worksheet><sheetData><row><c r='A1' t='s'><v>0</v></c><c r='C2'><v>12.5</v></c><c r='Q14' t='inlineStr'><is><t>caf&#233; &#128512;&#10;second line&#9;tab</t></is></c><c r='D2'><f>SUM(A1)</f><v>4</v></c></row></sheetData></worksheet>"}};
    for(String[] part:parts){z.putNextEntry(new ZipEntry(part[0]));z.write(part[1].getBytes(java.nio.charset.StandardCharsets.UTF_8));z.closeEntry();}
   }
   var cells=ExcelBook.read(p.toFile()).sheets.get("Test");
   if(cells.size()!=3||!cells.get(0).text()||!cells.get(0).value().equals("=literal")||!cells.get(1).address().equals("C2")||!cells.get(1).value().equals("12.5"))throw new AssertionError();
   if(!cells.get(2).address().equals("Q14") || !cells.get(2).value().equals("caf\u00e9 \ud83d\ude00\nsecond line\ttab")) throw new AssertionError("Unicode multiline value changed");
   System.out.println("PASS: Unicode, emoji, multiline, tabs, XLSX shared strings, literal formula-like text, sparse addresses, numeric values, formula skipping");
  }finally{Files.deleteIfExists(p);}
 }
}
