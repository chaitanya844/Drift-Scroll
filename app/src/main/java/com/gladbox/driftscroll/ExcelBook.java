package com.gladbox.driftscroll;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;

public final class ExcelBook {
    public record Cell(String address, String value, boolean text) {}
    public final LinkedHashMap<String, List<Cell>> sheets = new LinkedHashMap<>();
    private static Document xml(ZipFile zip, String path) throws Exception {
        ZipEntry entry = zip.getEntry(path);
        if (entry == null) throw new IOException("Missing workbook part: " + path);
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setEntityResolver((a,b) -> { throw new org.xml.sax.SAXException("External references are unsupported"); });
        // Android's DOM implementation does not support Xerces feature flags.
        // Decode first and reject DTDs before passing any content to the parser.
        try (InputStream in = zip.getInputStream(entry)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192]; int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            String content = checkedXml(out.toByteArray());
            return builder.parse(new org.xml.sax.InputSource(new StringReader(content)));
        }
    }
    public static String checkedXml(byte[] bytes) throws IOException {
        java.nio.charset.Charset charset = java.nio.charset.StandardCharsets.UTF_8;
        if (bytes.length >= 2) {
            if ((bytes[0] == (byte)0xff && bytes[1] == (byte)0xfe) || (bytes[0] == '<' && bytes[1] == 0))
                charset = java.nio.charset.StandardCharsets.UTF_16LE;
            else if ((bytes[0] == (byte)0xfe && bytes[1] == (byte)0xff) || (bytes[0] == 0 && bytes[1] == '<'))
                charset = java.nio.charset.StandardCharsets.UTF_16BE;
        }
        String content = charset.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        if (content.startsWith("\ufeff")) content = content.substring(1);
        if (content.indexOf('\0') >= 0 || content.contains("<!DOCTYPE") || content.contains("<!ENTITY"))
            throw new IOException("Office XML contains unsupported declarations or encoding. Save a fresh unencrypted copy in Office.");
        return content;
    }
    private static String value(Element e, String tag) {
        NodeList nodes = e.getElementsByTagNameNS("*", tag);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent();
    }
    public static ExcelBook read(File file) throws Exception {
        ExcelBook book = new ExcelBook();
        try (ZipFile zip = ImportCompatibility.openOffice(file, false)) {
            List<String> strings = new ArrayList<>();
            if (zip.getEntry("xl/sharedStrings.xml") != null) {
                NodeList nodes = xml(zip,"xl/sharedStrings.xml").getElementsByTagNameNS("*","si");
                for (int i=0;i<nodes.getLength();i++) {
                    NodeList parts = ((Element)nodes.item(i)).getElementsByTagNameNS("*","t");
                    StringBuilder s = new StringBuilder();
                    for(int j=0;j<parts.getLength();j++) s.append(parts.item(j).getTextContent());
                    strings.add(s.toString());
                }
            }
            Map<String,String> paths = new HashMap<>();
            NodeList rels = xml(zip,"xl/_rels/workbook.xml.rels").getElementsByTagNameNS("*","Relationship");
            for(int i=0;i<rels.getLength();i++) {
                Element r=(Element)rels.item(i);
                if ("External".equals(r.getAttribute("TargetMode"))) continue;
                String target=r.getAttribute("Target");
                String resolved=java.net.URI.create("xl/workbook.xml").resolve(target).normalize().getPath();
                if(resolved.startsWith("/"))resolved=resolved.substring(1);
                if(!resolved.startsWith("xl/") || resolved.contains(".."))throw new IOException("Invalid workbook relationship. Save a fresh .xlsx copy.");
                paths.put(r.getAttribute("Id"),resolved);
            }
            NodeList sheets=xml(zip,"xl/workbook.xml").getElementsByTagNameNS("*","sheet");
            for(int i=0;i<sheets.getLength();i++) {
                Element sheet=(Element)sheets.item(i);
                String path=paths.get(sheet.getAttributeNS("http://schemas.openxmlformats.org/officeDocument/2006/relationships","id"));
                if(path==null)path=paths.get(sheet.getAttributeNS("http://purl.oclc.org/ooxml/officeDocument/relationships","id"));
                if(path==null || !path.endsWith(".xml")) throw new IOException("Unsupported sheet relationship: "+sheet.getAttribute("name"));
                List<Cell> cells=new ArrayList<>();
                NodeList nodes=xml(zip,path).getElementsByTagNameNS("*","c");
                for(int j=0;j<nodes.getLength();j++) {
                    Element c=(Element)nodes.item(j);
                    if(c.getElementsByTagNameNS("*","f").getLength()>0) continue;
                    String type=c.getAttribute("t"), address=c.getAttribute("r"), v=value(c,"v");
                    boolean text=type.equals("s") || type.equals("inlineStr") || type.equals("str");
                    if(type.equals("s")) {
                        int index;try{index=Integer.parseInt(v);}catch(NumberFormatException e){throw new IOException("Invalid shared text reference at "+address);}
                        if(index<0||index>=strings.size())throw new IOException("Missing shared text at "+address+". Save a fresh .xlsx copy.");
                        v=strings.get(index);
                    }
                    else if(type.equals("inlineStr")) {
                        NodeList parts=c.getElementsByTagNameNS("*","t"); StringBuilder s=new StringBuilder();
                        for(int k=0;k<parts.getLength();k++) s.append(parts.item(k).getTextContent());
                        v=s.toString();
                    } else if(type.equals("b")) v=v.equals("1")?"TRUE":"FALSE";
                    else if(type.equals("e")) continue;
                    if(!v.isEmpty()) {
                        if(!text && !type.equals("b") && !v.matches("[-+]?[0-9]+(\\.[0-9]*)?([Ee][-+]?[0-9]+)?")) throw new IOException("Unsupported value at "+address);
                        if(!address.matches("[A-Z]{1,3}[1-9][0-9]{0,6}")) throw new IOException("Invalid cell address: "+address);
                        int column=0,k=0;while(k<address.length()&&Character.isLetter(address.charAt(k)))column=column*26+address.charAt(k++)-'A'+1;
                        if(column>16384 || Integer.parseInt(address.substring(k))>1048576)throw new IOException("Cell outside Excel limits: "+address);
                        v = v.replace("\r\n", "\n").replace('\r', '\n');
                        for(char ch:v.toCharArray()) if((ch<32 && ch!='\n' && ch!='\t') || ch==127) throw new IOException("Cell "+address+" contains an unsupported control character.");
                        cells.add(new Cell(address,v,text));
                    }
                }
                book.sheets.put(sheet.getAttribute("name"), cells);
            }
        }
        if(book.sheets.isEmpty())throw new IOException("This workbook has no supported worksheets.");
        return book;
    }
}
