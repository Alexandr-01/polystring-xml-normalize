/*
 * Copyright (C) 2010-2026 Evolveum and contributors
 *
 * This work is dual-licensed under the Apache License 2.0
 * and European Union Public License. See LICENSE file for details.
 */

package com.evolveum.midpoint.tools.polystring.xml;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.evolveum.midpoint.prism.impl.polystring.PassThroughPolyStringNormalizer;
import com.evolveum.midpoint.prism.polystring.PolyString;
import com.evolveum.midpoint.prism.polystring.PolyStringNormalizer;

/**
 * Rewrites sibling {@code orig}/{@code norm} PolyString elements (any prefix, e.g. {@code t:orig}) so that
 * {@code norm} matches {@link PassThroughPolyStringNormalizer} applied to {@code orig}.
 * <p>
 * Usage: {@code java -jar polystring-xml-normalize.jar <input.xml>}
 * Output: {@code norm-<basename>} in the same directory as the input file.
 */
public final class PolystringXmlNormalizeMain {

    private static final String LOCAL_ORIG = "orig";
    private static final String LOCAL_NORM = "norm";
    private static final String OUT_PREFIX = "norm-";

    public static void main(String[] args) throws Exception {
        if (args.length != 1) {
            System.err.println("Usage: java -jar polystring-xml-normalize.jar <input.xml|input.txt>");
            System.err.println("Writes: <same-dir>/" + OUT_PREFIX + "<basename>");
            System.exit(2);
        }

        File in = new File(args[0]).getAbsoluteFile();
        if (!in.isFile()) {
            System.err.println("Not a file: " + in);
            System.exit(1);
        }

        File out = new File(in.getParentFile(), OUT_PREFIX + in.getName());
        PolyStringNormalizer normalizer = PassThroughPolyStringNormalizer.instance();

        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        DocumentBuilder db = dbf.newDocumentBuilder();
        Document doc = db.parse(in);

        int[] fixed = new int[] { 0 };
        Element root = doc.getDocumentElement();
        if (root != null) {
            walkAndNormalizePolyStrings(root, normalizer, fixed);
        }

        writeDocument(doc, out);

        System.out.println("Wrote " + out.getAbsolutePath() + " (PolyString pairs updated: " + fixed[0] + ")");
    }

    private static void walkAndNormalizePolyStrings(Element element, PolyStringNormalizer normalizer, int[] fixed) {
        Element orig = findDirectChildElementByLocalName(element, LOCAL_ORIG);
        Element norm = findDirectChildElementByLocalName(element, LOCAL_NORM);
        if (orig != null && norm != null) {
            String origText = orig.getTextContent();
            PolyString ps = new PolyString(origText);
            ps.recompute(normalizer);
            norm.setTextContent(ps.getNorm());
            fixed[0]++;
        }

        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node n = children.item(i);
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                walkAndNormalizePolyStrings((Element) n, normalizer, fixed);
            }
        }
    }

    private static Element findDirectChildElementByLocalName(Element parent, String localName) {
        NodeList nl = parent.getChildNodes();
        for (int i = 0; i < nl.getLength(); i++) {
            Node n = nl.item(i);
            if (n.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element e = (Element) n;
            if (localName.equals(e.getLocalName())) {
                return e;
            }
        }
        return null;
    }

    private static void writeDocument(Document doc, File out) throws Exception {
        TransformerFactory tf = TransformerFactory.newInstance();
        Transformer t = tf.newTransformer();
        t.setOutputProperty(OutputKeys.ENCODING, StandardCharsets.UTF_8.name());
        t.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
        t.setOutputProperty(OutputKeys.INDENT, "yes");
        try {
            t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
        } catch (IllegalArgumentException ignored) {
            // optional for non-Xalan transformers
        }

        try (FileOutputStream fos = new FileOutputStream(out);
                Writer w = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
            t.transform(new DOMSource(doc), new StreamResult(w));
        }
    }

    private PolystringXmlNormalizeMain() {
    }
}
