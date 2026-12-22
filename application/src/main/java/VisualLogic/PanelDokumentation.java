/*
 * Copyright (C) 2020 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package VisualLogic;

import static java.awt.image.BufferedImage.TYPE_INT_RGB;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.Locale;
import java.util.Objects;

import javax.swing.JEditorPane;
import javax.swing.JTabbedPane;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLFrameHyperlinkEvent;

import org.tinylog.Logger;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.UIStyle;
import com.github.mylibrelab.ui.palette.PaletteEntry;

/**
 * @author Homer
 */
public class PanelDokumentation extends javax.swing.JPanel {

    String mainPath;

    public MyImage doc_image = new MyImage();

    JTabbedPane tabPane;
    public String selectedLanguage = "en";
    private FrameMain owner;
    private Element element = null;

    /**
     * Creates new form PanelDokumentation
     */
    public PanelDokumentation() {
        initComponents();
        jPanel3.add(doc_image, BorderLayout.CENTER);
        showElement("", false);

        jEditorPane1.addHyperlinkListener(new HyperlinkListener() {
            public void hyperlinkUpdate(HyperlinkEvent e) {
                // Das aendern des Mauszeigers geht ab
                // Java 1.3 auch automatisch
                if (e.getEventType() == HyperlinkEvent.EventType.ENTERED) {
                    ((JEditorPane) e.getSource()).setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                } else if (e.getEventType() == HyperlinkEvent.EventType.EXITED) {
                    ((JEditorPane) e.getSource()).setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
                } else // Hier wird auf ein Klick reagiert
                if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                    JEditorPane pane = (JEditorPane) e.getSource();
                    if (e instanceof HTMLFrameHyperlinkEvent) {
                        HTMLFrameHyperlinkEvent evt = (HTMLFrameHyperlinkEvent) e;
                        HTMLDocument doc = (HTMLDocument) pane.getDocument();
                        doc.processHTMLFrameHyperlinkEvent(evt);
                    } else {
                        try {
                            // Normaler Link
                            pane.setPage(e.getURL());
                        } catch (Throwable t) {
                            Logger.error(t);
                        }
                    }
                }
            }
        });
    }

    /**
     * Creates and arranges the components.
     */
    private void initComponents() {

        jPanel2 = new javax.swing.JPanel();
        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        jPanel3 = new javax.swing.JPanel();
        jScrollPane1 = new javax.swing.JScrollPane();
        jEditorPane1 = new javax.swing.JEditorPane();

        setLayout(new java.awt.BorderLayout());

        jPanel2.setLayout(new java.awt.BorderLayout());

        jPanel1.setLayout(new java.awt.BorderLayout());

        UIStyle.withBoldFont(jLabel1);
        jLabel1.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 4, 8));
        jPanel1.add(jLabel1, java.awt.BorderLayout.NORTH);

        jPanel3.setBackground(new java.awt.Color(255, 255, 255));
        jPanel3.setEnabled(false);
        jPanel1.add(jPanel3, java.awt.BorderLayout.CENTER);

        jPanel2.add(jPanel1, java.awt.BorderLayout.NORTH);

        jScrollPane1.setBorder(null);
        jScrollPane1.setEnabled(false);

        jEditorPane1.setEditable(false);
        jEditorPane1.setBorder(javax.swing.BorderFactory.createEmptyBorder(1, 10, 1, 10));
        // The pages and their pictures are made for a white background.
        jEditorPane1.setBackground(Color.WHITE);
        jEditorPane1.setForeground(Color.BLACK);
        jScrollPane1.setViewportView(jEditorPane1);

        jPanel2.add(jScrollPane1, java.awt.BorderLayout.CENTER);

        add(jPanel2, java.awt.BorderLayout.CENTER);
    }

    public void setSelectedLanguage(String language) {

        if (language.length() == 0) {

            String strLocale = Locale.getDefault().toString();

            if (strLocale.equalsIgnoreCase("de_DE")) {
                language = "de";
            }
            if (strLocale.equalsIgnoreCase("en_US")) {
                language = "en";
            }
            if (strLocale.equalsIgnoreCase("es_ES")) {
                language = "es";
            }
        }
        selectedLanguage = language;
    }

    private void loadDoc(String filename, JEditorPane pane) {
        URL url = null;
        try {
            url = new URL("file:" + filename);
        } catch (IOException ex) {
            Logger.error(ex);
        }


        pane.setContentType("text/html");
        try {
            pane.setPage(url);
        } catch (IOException ioException) {
            Logger.error(url);
        }

    }

    /** The element whose pins are shown or null. */
    public Element getElement() {
        return element;
    }

    public void openElementDocFile(FrameMain owner, Element element) {
        this.element = element;

        // Delete Inhalt

        jEditorPane1.setText("");
        jEditorPane1.setContentType("text");

        Image img = new BufferedImage(10, 10, TYPE_INT_RGB);
        img.getGraphics().setColor(Color.WHITE);
        img.getGraphics().fillRect(0, 0, 100, 100);

        doc_image.setImage(img);

        showElement("", false);

        if (owner == null || element == null) {
            return;
        }

        String docFileName = "";

        this.owner = owner;

        mainPath = element.docPath;

        docFileName = mainPath + "doc_en.html";
        if (!new File(docFileName).exists()) {
            docFileName = mainPath + "doc_en/index.html";
        }
        if (!new File(docFileName).exists()) {
            docFileName = mainPath + "doc.html";
        }
        boolean hasDocumentation = new File(docFileName).exists();
        if (hasDocumentation) {
            loadDoc(docFileName, jEditorPane1);
        }

        if (element.owner.equals(owner.getActualBasis().getCircuitBasis())) {
            img = element.getImage();
        } else {
            img = owner.createImageOfElement(element);
        }

        doc_image.setImage(img);

        String caption = "";
        String strLocale = selectedLanguage;
        if (strLocale.equalsIgnoreCase("de")) {
            caption = element.definition_def.captionDE;
        }
        if (strLocale.equalsIgnoreCase("en")) {
            caption = element.definition_def.captionEN;
        }
        if (strLocale.equalsIgnoreCase("es")) {
            caption = element.definition_def.captionES;
        }

        if (caption.isBlank()) {
            // Most elements of users have a name in one language only.
            caption = Objects.requireNonNullElse(element.getNameLocalized(), element.getInternName());
        }

        showElement(PaletteEntry.readableName(caption), hasDocumentation);
    }

    /**
     * Shows either the picture with the pins and the documentation of an element or what to do to see
     * them.
     */
    private void showElement(String caption, boolean hasDocumentation) {
        boolean empty = caption == null || caption.isEmpty();
        jLabel1.setText(empty ? Resources.getString("documentation.empty")
                : Resources.getString("documentation.pins").replace("{0}", caption));
        jPanel3.setVisible(!empty);
        jScrollPane1.setVisible(!empty && hasDocumentation);
        revalidate();
        repaint();
    }

    // Variables declaration - do not modify
    private javax.swing.JEditorPane jEditorPane1;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JPanel jPanel2;
    private javax.swing.JPanel jPanel3;
    private javax.swing.JScrollPane jScrollPane1;
    // End of variables declaration
}
