package com.gladbox.driftscroll;
import java.io.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;
public final class DocxText {
    private static boolean wordNamespace(String uri){return NS.equals(uri)||"http://purl.oclc.org/ooxml/wordprocessingml/main".equals(uri);}
    private static final String NS="http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    public static String read(File file) throws Exception {
        try(ZipFile zip=ImportCompatibility.openOffice(file, true)){
            ZipEntry entry=zip.getEntry("word/document.xml");
            if(entry==null)throw new IOException("No Word document body found.");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=zip.getInputStream(entry)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)bytes.write(buffer,0,n);}
            DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
            DocumentBuilder parser=factory.newDocumentBuilder();
            parser.setEntityResolver((a,b)->{throw new org.xml.sax.SAXException("External entities unsupported");});
            Document doc=parser.parse(new org.xml.sax.InputSource(new StringReader(ExcelBook.checkedXml(bytes.toByteArray()))));
            NodeList body=doc.getElementsByTagNameNS(NS,"body");
            if(body.getLength()==0)body=doc.getElementsByTagNameNS("http://purl.oclc.org/ooxml/wordprocessingml/main","body");
            if(body.getLength()==0)throw new IOException("No supported Word document body found.");
            StringBuilder text=new StringBuilder();append(body.item(0),text);
            return SourceText.normalize(text.toString());
        }
    }
    private static void append(Node node,StringBuilder out){
        if(node instanceof Element e && wordNamespace(e.getNamespaceURI())){
            String name=e.getLocalName();
            if(name.equals("del")||name.equals("moveFrom")||name.equals("drawing")||name.equals("pict"))return;
            if(name.equals("t")){out.append(e.getTextContent());return;}
            if(name.equals("tab")){out.append('\t');return;}
            if(name.equals("br")||name.equals("cr")){out.append('\n');return;}
            if(name.equals("noBreakHyphen")){out.append('\u2011');return;}
        }
        for(Node child=node.getFirstChild();child!=null;child=child.getNextSibling())append(child,out);
        if(node instanceof Element e && wordNamespace(e.getNamespaceURI()) && e.getLocalName().equals("p"))out.append('\n');
    }
}
