package com.gladbox.driftscroll;

import java.io.*;
import java.util.zip.*;

/** Content checks shared by standalone imports and Flow. Never changes source files. */
public final class ImportCompatibility {
    private ImportCompatibility() {}
    public static boolean needsDirectText(String text) {
        for (int i=0;i<text.length();i++) if(text.charAt(i)>126) return true;
        return false;
    }
    public static void requireText(byte[] bytes) throws IOException {
        if(starts(bytes,0x50,0x4b,3,4)||starts(bytes,0x50,0x4b,5,6))
            throw new IOException("This is an archive or Office document, not plain text. Use .xlsx for Excel or .docx for Word in Flow; export code as a plain-text .txt file.");
        if(starts(bytes,0xd0,0xcf,0x11,0xe0)) throw new IOException("This is an older or encrypted Office file. Save an unencrypted .xlsx or .docx copy for its task.");
        if(starts(bytes,0x25,0x50,0x44,0x46)||starts(bytes,0x89,0x50,0x4e,0x47)||starts(bytes,0xff,0xd8,0xff)||starts(bytes,0x7b,0x5c,0x72,0x74,0x66))
            throw new IOException("This is a PDF, image or rich-text document. Export its text as plain .txt before code typing.");
    }
    private static boolean starts(byte[] b,int... prefix) {
        if(b.length<prefix.length)return false;
        for(int i=0;i<prefix.length;i++)if((b[i]&255)!=prefix[i])return false;
        return true;
    }
    public static ZipFile openOffice(File file, boolean word) throws IOException {
        ZipFile zip;
        try { zip=new ZipFile(file); }
        catch(ZipException e){throw new IOException("Not a readable " +(word?".docx":".xlsx")+" file. Open it in Office and Save As a new, unencrypted copy; renaming its extension is not enough.",e);}
        String part=word?"word/document.xml":"xl/workbook.xml";
        if(zip.getEntry(part)==null){
            boolean other=zip.getEntry(word?"xl/workbook.xml":"word/document.xml")!=null;
            zip.close();
            throw new IOException(other ? "Wrong task: this contains "+(word?"an Excel workbook; use Excel typing (.xlsx).":"a Word document; use Word typing in Flow (.docx).") : "Missing "+part+". Save a fresh "+(word?".docx":".xlsx")+" copy in Office.");
        }
        return zip;
    }
}
