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

package Peditor;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

import com.github.mylibrelab.resources.Resources;
import com.github.mylibrelab.ui.ThemeColors;
import com.github.mylibrelab.ui.UIUtil;
import com.github.mylibrelab.ui.listeners.DocumentChangeListener;

import CustomColorPicker.CustomColorPicker;
import VisualLogic.DialogFontChooser;
import VisualLogic.Element;
import VisualLogic.ExtensionFileFilter;
import VisualLogic.VMObject;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSByte;
import VisualLogic.variables.VSColor;
import VisualLogic.variables.VSColorAdvanced;
import VisualLogic.variables.VSComboBox;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSFile;
import VisualLogic.variables.VSFont;
import VisualLogic.variables.VSImage;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSProperties;
import VisualLogic.variables.VSPropertyDialog;
import VisualLogic.variables.VSString;

interface PEIF {

    void changed();

    Object getReference();
}


class VSNope extends VSObject {

}


class ComboBoxEditor extends JComboBox implements PEIF, ActionListener {

    private final VSComboBox referenz;
    private final PropertyEditorItem item;

    @Override
    public Object getReference() {
        return referenz;
    }

    public void jChanged() {
        item.processChanged();
    }

    public ComboBoxEditor(PropertyEditorItem item, VSComboBox referenz) {
        super();
        this.referenz = referenz;
        this.item = item;

        for (int i = 0; i < referenz.getSize(); i++) {
            this.addItem(referenz.getItem(i));
        }

        // The stored index can be stale, e.g. for a serial port which is no longer attached.
        if (referenz.selectedIndex >= -1 && referenz.selectedIndex < getItemCount()) {
            setSelectedIndex(referenz.selectedIndex);
        }

        addActionListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        JComboBox cb = (JComboBox) e.getSource();
        referenz.selectedIndex = cb.getSelectedIndex();
        jChanged();
    }

    @Override
    public void changed() {}
}


class NopeEditor extends JPanel implements PEIF {

    @Override
    public void changed() {

    }

    @Override
    public Object getReference() {
        return null;
    }
}


class BooleanEditor extends JCheckBox implements PEIF {

    private final VSBoolean referenz;
    private final PropertyEditorItem item;

    @Override
    public Object getReference() {
        return referenz;
    }

    public void jChanged() {
        item.processChanged();
    }

    public BooleanEditor(PropertyEditorItem item, VSBoolean referenz) {
        super();
        this.referenz = referenz;
        this.item = item;

        setSelected(referenz.getValue());

        addActionListener(new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                jChanged();
            }
        });
    }

    @Override
    public void changed() {
        referenz.setValue(this.isSelected());
    }
}


class AdvancedColorEditor extends JPanel implements PEIF {

    private final VSColorAdvanced referenz;
    private final PropertyEditorItem item;
    private final JFrame frame;
    private final JButton button = new JButton("...");

    @Override
    public Object getReference() {
        return referenz;
    }

    public void setValue(int modus, Point p1, Point p2, Color color1, Color color2, int color1Transparency,
            int color2Transparency, boolean wiederholung) {
        referenz.setValue(modus, p1, p2, color1, color2, color1Transparency, color2Transparency, wiederholung);
        item.processChanged();
    }

    public void jChanged() {
        item.processChanged();
    }

    private VSColorAdvanced getRef() {
        return referenz;
    }

    public JFrame getFrame() {
        return frame;
    }

    public AdvancedColorEditor(PropertyEditorItem item, JFrame frame, VSColorAdvanced referenz, double min,
            double max) {
        super();
        this.referenz = referenz;
        this.item = item;

        this.frame = frame;

        this.setLayout(new BorderLayout());
        this.add(button, BorderLayout.CENTER);
        button.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                CustomColorPicker frm = new CustomColorPicker(null, true);

                CustomColorPicker.modus = getRef().modus;
                CustomColorPicker.p1 = getRef().p1;
                CustomColorPicker.p2 = getRef().p2;
                CustomColorPicker.color1 = getRef().color1;
                CustomColorPicker.color2 = getRef().color2;
                CustomColorPicker.color1Transparency = getRef().color1Transparency;
                CustomColorPicker.color2Transparency = getRef().color2Transparency;
                CustomColorPicker.wiederholung = getRef().wiederholung;
                frm.init();
                frm.setVisible(true);
                if (CustomColorPicker.result) {
                    setValue(CustomColorPicker.modus, CustomColorPicker.p1, CustomColorPicker.p2,
                            CustomColorPicker.color1, CustomColorPicker.color2, CustomColorPicker.color1Transparency,
                            CustomColorPicker.color2Transparency, CustomColorPicker.wiederholung);
                }
                // Color bgColor =
                // JColorChooser.showDialog(getFrame(),java.util.ResourceBundle.getBundle("Peditor/PropertyEditor").getString("Choose
                // Background Color"),getColor());
                // if (bgColor != null) setColor(bgColor);
                // jChanged();
            }
        });
    }

    @Override
    public void changed() {
        // referenz.setValue(button.getBackground());
    }
}


class ColorEditor extends JPanel implements PEIF {

    private final VSColor referenz;
    private final PropertyEditorItem item;
    private final JFrame frame;
    private final JButton button = new JButton("...");

    @Override
    public Object getReference() {
        return referenz;
    }

    private void setColor(Color color) {
        referenz.setValue(color);
        showColor();
        item.processChanged();
    }

    public void jChanged() {
        item.processChanged();
    }

    private Color getColor() {
        return referenz.getValue();
    }

    public JFrame getFrame() {
        return frame;
    }

    public ColorEditor(PropertyEditorItem item, JFrame frame, VSColor referenz, double min, double max) {
        super();
        this.referenz = referenz;
        this.item = item;

        this.frame = frame;

        button.setIcon(new ColorIcon(referenz));
        button.setHorizontalAlignment(javax.swing.SwingConstants.LEADING);
        showColor();
        this.setLayout(new BorderLayout());
        this.add(button, BorderLayout.CENTER);
        button.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                Color bgColor = JColorChooser.showDialog(getFrame(), java.util.ResourceBundle
                        .getBundle("Peditor/PropertyEditor").getString("Choose Background Color"), getColor());
                if (bgColor != null) {
                    setColor(bgColor);
                }
            }
        });
    }

    private void showColor() {
        Color color = getColor();
        button.setText(color == null ? "" : String.format("#%06X", color.getRGB() & 0xffffff));
        button.repaint();
    }

    @Override
    public void changed() {}
}


class ColorIcon implements javax.swing.Icon {

    private static final int WIDTH = 24;
    private static final int HEIGHT = 12;

    private final VSColor color;

    ColorIcon(VSColor color) {
        this.color = color;
    }

    @Override
    public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
        if (color.getValue() != null) {
            g.setColor(color.getValue());
            g.fillRect(x, y, WIDTH, HEIGHT);
        }
        g.setColor(ThemeColors.secondaryText(c.getBackground()));
        g.drawRect(x, y, WIDTH - 1, HEIGHT - 1);
    }

    @Override
    public int getIconWidth() {
        return WIDTH;
    }

    @Override
    public int getIconHeight() {
        return HEIGHT;
    }
}


class ReadonlySelector extends JButton implements PEIF {

    private final VSObject referenz;
    private final PropertyEditorItem item;

    @Override
    public Object getReference() {
        return referenz;
    }

    private void callElementPropertyMethode() {

    }

    public void jChanged() {

    }

    public ReadonlySelector(PropertyEditorItem item, VSObject referenz) {
        super();
        this.item = item;
        this.referenz = referenz;

        setText("...");

        // System.out.println("ref="+referenz.class.ge());
        this.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                callElementPropertyMethode();
                jChanged();
            }
        });
    }

    @Override
    public void changed() {}
}


class OpenPropertyDialogEditor extends JPanel implements PEIF {

    private final VSPropertyDialog referenz;
    private final Element element;
    private final JButton button = new JButton("...");
    private final JLabel label = new JLabel("XXXXX");
    private final PropertyEditorItem item;

    @Override
    public Object getReference() {
        return referenz;
    }

    private void callElementPropertyMethode() {
        if (element != null) {
            if (element.classRef != null) {
                element.classRef.xopenPropertyDialog();
            }
        }
    }

    public void jChanged() {
        item.processChanged();
        label.setText(referenz.getText());
    }

    public OpenPropertyDialogEditor(PropertyEditorItem item, Element element, VSPropertyDialog referenz) {
        super();
        this.item = item;
        this.element = element;
        this.referenz = referenz;

        this.setLayout(new BorderLayout());
        this.add(label, BorderLayout.CENTER);
        this.add(button, BorderLayout.EAST);

        label.setText(referenz.getText());

        button.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent evt) {
                callElementPropertyMethode();
                jChanged();
            }
        });
    }

    @Override
    public void changed() {}
}


class FileEditor extends JPanel implements PEIF {

    private final VSFile referenz;
    private static String letztesVerzeichniss = ".";
    private final PropertyEditorItem item;
    private String path = "";
    private final JFrame frame;
    private final JLabel label = new JLabel("   ");
    private final JButton button = new JButton("...");

    @Override
    public Object getReference() {
        return referenz;
    }

    private void mySetFile(String filename) {
        if (referenz != null) {
            referenz.setValue(filename);
        }

        path = filename;
        if (item.element != null) {
            item.element.classRef.propertyChanged(referenz);
        }
        if (item.element != null) {
            item.element.propertyChanged(referenz);
        }
    }

    public JFrame getFrame() {
        return frame;
    }

    public void jChanged() {
        if (item != null) {
            item.processChanged();
        }
    }

    private String myGetFile() {
        if (referenz != null) {
            return referenz.getValue();
        } else {
            return "";
        }
    }

    public FileEditor(PropertyEditorItem item, JFrame frame, VSFile referenz) {
        super();
        this.referenz = referenz;
        this.item = item;
        this.frame = frame;

        this.setLayout(new BorderLayout());


        add(label, java.awt.BorderLayout.CENTER);
        add(button, java.awt.BorderLayout.EAST);

        button.addActionListener(new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                JFileChooser chooser = new JFileChooser();

                Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                int mitteX = (int) screenSize.getWidth() / 2;
                int mitteY = (int) screenSize.getHeight() / 2;

                chooser.setLocation(mitteX - getWidth() / 2 - 200, mitteY - getHeight() / 2 - 200);

                chooser.setCurrentDirectory(new java.io.File(letztesVerzeichniss));

                ExtensionFileFilter filter = new ExtensionFileFilter();

                VSFile ref = ((VSFile) getReference());
                for (int i = 0; i < ref.getExtensionsCount(); i++) {
                    filter.addExtension(ref.getExtension(i));
                }

                filter.setDescription(ref.getDescription());

                chooser.addChoosableFileFilter(filter);

                int returnVal = chooser.showOpenDialog(null);

                if (returnVal == JFileChooser.APPROVE_OPTION) {
                    letztesVerzeichniss = chooser.getCurrentDirectory().getPath();
                    mySetFile(chooser.getSelectedFile().getAbsolutePath());
                    jChanged();
                }
            }
        });
    }

    @Override
    public void changed() {
        referenz.setValue(path);
    }
}


class FontEditor extends JPanel implements PEIF {

    public VSFont referenz;
    private final PropertyEditorItem item;
    private final JLabel label = new JLabel("");
    private JFrame frame = null;
    private final JButton button = new JButton("...");

    @Override
    public Object getReference() {
        return referenz;
    }

    private void mySetFont(Font font) {
        referenz.setValue(font);
        // setFont(font);
        label.setText(font.getName());
        if (item.element != null) {
            item.element.classRef.propertyChanged(referenz);
        }
        if (item.element != null) {
            item.element.propertyChanged(referenz);
        }
    }

    public void jChanged() {
        item.processChanged();
    }

    private Font myGetFont() {
        return referenz.getValue();
    }

    public JFrame getFrame() {
        return frame;
    }

    public FontEditor(PropertyEditorItem item, JFrame frame, VSFont referenz) {
        super();
        this.referenz = referenz;
        this.item = item;
        this.frame = frame;

        this.setLayout(new BorderLayout());


        add(label, java.awt.BorderLayout.CENTER);
        add(button, java.awt.BorderLayout.EAST);

        label.setText(referenz.getValue().getName());

        button.addActionListener(new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                DialogFontChooser chooser = new DialogFontChooser(getFrame(), true);

                Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                int mitteX = (int) screenSize.getWidth() / 2;
                int mitteY = (int) screenSize.getHeight() / 2;

                chooser.setFont(myGetFont());
                chooser.setLocation(mitteX - getWidth() / 2 - 200, mitteY - getHeight() / 2 - 200);

                chooser.setVisible(true);
                if (DialogFontChooser.result) {
                    mySetFont(chooser.getNewFont());
                    jChanged();
                }
            }
        });
    }

    @Override
    public void changed() {
        referenz.setValue(myGetFont());
    }
}


/**
 * A text field for a value. The value is taken over by the return key or as soon as the field
 * looses the focus. Invalid
 * texts are marked and do not change the value.
 */
abstract class ValueEditor extends JTextField implements PEIF {

    private final VSObject referenz;
    private final PropertyEditorItem item;
    private final String hint;

    protected ValueEditor(PropertyEditorItem item, VSObject referenz, String hint) {
        this.item = item;
        this.referenz = referenz;
        this.hint = hint;
        setToolTipText(hint);
        addActionListener(e -> commit());
        addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent evt) {
                commit();
            }
        });
        getDocument().addDocumentListener((DocumentChangeListener) e -> setInvalid(false));
    }

    @Override
    public Object getReference() {
        return referenz;
    }

    /** Returns the current value as text. */
    protected abstract String format();

    /**
     * Takes over a value.
     *
     * @throws NumberFormatException if the text is not a valid value.
     */
    protected abstract void parse(String text);

    protected final void showValue() {
        setText(format());
        setCaretPosition(0);
    }

    private void commit() {
        if (!isEditable() || !isEnabled() || getText().equals(format()) || item.isClosed()) {
            return;
        }
        try {
            // Also checks the text, the value is not changed if it is invalid.
            parse(getText().trim());
        } catch (NumberFormatException e) {
            setInvalid(true);
            return;
        }
        String text = getText();
        item.processChanged();
        if (text.equals(getText())) {
            showValue();
        }
    }

    private void setInvalid(boolean invalid) {
        putClientProperty("JTextComponent.hasError", invalid);
        setToolTipText(
                invalid ? Resources.getString("properties.invalid").replace("{0}", getText()) + " " + hint : hint);
        repaint();
    }

    protected static String range(double min, double max) {
        boolean whole = min == Math.rint(min) && max == Math.rint(max) && Math.abs(min) < 1e9 && Math.abs(max) < 1e9;
        return Resources.getString("properties.range")
                .replace("{0}", whole ? Long.toString((long) min) : Double.toString(min))
                .replace("{1}", whole ? Long.toString((long) max) : Double.toString(max));
    }

    @Override
    public void changed() {
        parse(getText().trim());
    }
}


class DoubleEditor extends ValueEditor {

    private final VSDouble value;
    private final double min;
    private final double max;

    public DoubleEditor(PropertyEditorItem item, VSDouble value, double min, double max) {
        super(item, value, range(min, max));
        this.value = value;
        this.min = min;
        this.max = max;
        showValue();
    }

    @Override
    protected String format() {
        return Double.toString(value.getValue());
    }

    @Override
    protected void parse(String text) {
        // A comma is the decimal separator in many countries.
        value.setValue(Math.min(max, Math.max(min, Double.parseDouble(text.replace(',', '.')))));
    }
}


class IntegerEditor extends ValueEditor {

    private final VSInteger value;
    private final int min;
    private final int max;

    public IntegerEditor(PropertyEditorItem item, VSInteger value, int min, int max) {
        super(item, value, range(min, max));
        this.value = value;
        this.min = min;
        this.max = max;
        showValue();
    }

    @Override
    protected String format() {
        return Integer.toString(value.getValue());
    }

    @Override
    protected void parse(String text) {
        value.setValue(Math.min(max, Math.max(min, Integer.parseInt(text))));
    }
}


class ByteEditor extends ValueEditor {

    private final VSByte value;
    private final int min;
    private final int max;

    public ByteEditor(PropertyEditorItem item, VSByte value, int min, int max) {
        super(item, value, range(min, max));
        this.value = value;
        this.min = min;
        this.max = max;
        showValue();
    }

    @Override
    protected String format() {
        return Short.toString(VSByte.toSigned(value.getValue()));
    }

    @Override
    protected void parse(String text) {
        value.setValue(VSByte.toUnsigned((short) Math.min(max, Math.max(min, Integer.parseInt(text)))));
    }
}


class ImageEditor extends JPanel implements PEIF {

    private final VSImage referenz;
    private static String letztesVerzeichniss = ".";
    private final PropertyEditorItem item;
    private String path = "";
    private final JFrame frame;
    private final JLabel label = new JLabel("   ");
    private final JButton button = new JButton("...");

    @Override
    public Object getReference() {
        return referenz;
    }

    private void mySetFile(String filename) {
        if (referenz != null) {
            referenz.loadImage(filename);
        }

        path = filename;
        if (item.element != null) {
            item.element.classRef.propertyChanged(referenz);
        }
        if (item.element != null) {
            item.element.propertyChanged(referenz);
        }
    }

    public JFrame getFrame() {
        return frame;
    }

    public void jChanged() {
        if (item != null) {
            item.processChanged();
        }
    }

    public ImageEditor(PropertyEditorItem item, JFrame frame, VSImage referenz) {
        super();
        this.referenz = referenz;
        this.item = item;
        this.frame = frame;

        this.setLayout(new BorderLayout());


        add(label, java.awt.BorderLayout.CENTER);
        add(button, java.awt.BorderLayout.EAST);

        button.addActionListener(new java.awt.event.ActionListener() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                JFileChooser chooser = new JFileChooser();

                Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                int mitteX = (int) screenSize.getWidth() / 2;
                int mitteY = (int) screenSize.getHeight() / 2;

                chooser.setLocation(mitteX - getWidth() / 2 - 200, mitteY - getHeight() / 2 - 200);

                chooser.setCurrentDirectory(new java.io.File(letztesVerzeichniss));

                ExtensionFileFilter filter = new ExtensionFileFilter();

                filter.addExtension("gif");
                filter.addExtension("png");
                filter.addExtension("jpg");
                // filter.setDescription(ref.getDescription());

                chooser.addChoosableFileFilter(filter);

                int returnVal = chooser.showOpenDialog(null);

                if (returnVal == JFileChooser.APPROVE_OPTION) {
                    letztesVerzeichniss = chooser.getCurrentDirectory().getPath();
                    mySetFile(chooser.getSelectedFile().getAbsolutePath());
                    jChanged();
                }
            }
        });
    }

    @Override
    public void changed() {
        referenz.loadImage(path);
    }
}


class PropertiesEditor extends JButton implements PEIF, ActionListener {

    private final VSProperties referenz;
    private final PropertyEditorItem item;
    private final JFrame frame;
    private final VMObject vmobject;

    @Override
    public Object getReference() {
        return referenz;
    }

    public void pChanged() {
        item.processChanged();
    }

    public PropertiesEditor(PropertyEditorItem item, JFrame frame, VMObject vmobject, VSProperties referenz) {
        super();
        this.referenz = referenz;
        this.item = item;
        this.frame = frame;
        this.vmobject = vmobject;

        addActionListener(this);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        DialogPropertiesChoice frm = new DialogPropertiesChoice(frame, true, vmobject);

        frm.execute();
        if (DialogPropertiesChoice.result) {
            vmobject.owner.setChanged(true);
            int newVersion = 0;
            try {
                newVersion = Integer.parseInt(vmobject.owner.basisVersion);
            } catch (NumberFormatException ex) {
                org.tinylog.Logger.error(ex);
            }
            newVersion++;
            vmobject.owner.basisVersion = "" + newVersion;

            Collections.copy(vmobject.propertyList, DialogPropertiesChoice.props);
        }
    }

    @Override
    public void changed() {
        // referenz.setValue(getText());
    }
}


class StringEditor extends ValueEditor {

    private final VSString value;

    public StringEditor(PropertyEditorItem item, VSString value) {
        super(item, value, null);
        this.value = value;
        showValue();
    }

    @Override
    protected String format() {
        return value.getValue() == null ? "" : value.getValue();
    }

    @Override
    protected void parse(String text) {
        value.setValue(getText());
    }
}


/**
 * @author Homer
 */
public class PropertyEditor extends JPanel {

    private static final int GAP = 4;
    private static final int LABEL_WIDTH = 120;

    /** The groups in the order on the screen. */
    enum Group {
        GENERAL("properties.general"),
        SETTINGS("properties.settings"),
        POSITION("properties.position");

        private final String key;

        Group(String key) {
            this.key = key;
        }
    }

    private final List<PropertyEditorItem> liste = new ArrayList<>();
    public Element element;
    public VMObject vmobject;
    private final JFrame frame;
    public boolean locked = false;
    public int mode = 0;
    private final Form form = new Form();
    private boolean updating = false;

    public void setElement(Element element) {
        this.element = element;
        this.vmobject = element.owner;
        element.initVars();

        addItem(Group.GENERAL, getText("caption"), element.vCaption, 0, 0, true);
        addItem(Group.GENERAL, getText("Show_Caption"), element.vShowCaption, 0, 0, true);
        addItem(Group.POSITION, getText("Left"), element.vLeft, 0, 999999, true);
        addItem(Group.POSITION, getText("Top"), element.vTop, 0, 999999, true);

        if (element.owner == element.owner.owner.getFrontBasis()) {
            addItem(Group.GENERAL, getText("Visible"), element.vVisible, 0, 0, true);
        }

        boolean editable = element.isResizable();
        addItem(Group.POSITION, getText("Width"), element.vWidth, 0, 99999, editable);
        addItem(Group.POSITION, getText("Height"), element.vHeight, 0, 99999, editable);
    }

    private static String getText(String key) {
        return java.util.ResourceBundle.getBundle("Peditor/PropertyEditor").getString(key);
    }

    public void setVMObject(VMObject vmobject) {
        this.vmobject = vmobject;
        this.element = null;
    }

    /**
     * Creates new form PropertyEditor
     */
    public PropertyEditor(JFrame frame) {
        super(new BorderLayout());
        this.frame = frame;
        JScrollPane scrollPane = new JScrollPane(form, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        add(scrollPane, BorderLayout.CENTER);
        clear();
    }

    /**
     * Shows the items which have been added since the last call of {@link #clear()}.
     */
    public void reorderItems() {
        if (vmobject != null && !vmobject.owner.isLoading()) {
            UIUtil.runAndWait(this::arrange);
        }
    }

    public void clear() {
        liste.clear();
        // Items are added immediately afterwards in most cases.
        if (!updating) {
            updating = true;
            SwingUtilities.invokeLater(() -> {
                if (updating) {
                    arrange();
                }
            });
        }
    }

    private void arrange() {
        updating = false;
        form.removeAll();
        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.LINE_START;
        c.gridy = 0;
        List<PropertyEditorItem> items = new ArrayList<>(liste);
        for (Group group : Group.values()) {
            boolean first = true;
            for (PropertyEditorItem item : items) {
                if (item.group == group) {
                    if (first) {
                        first = false;
                        addTitle(group, c);
                    }
                    addRow(item, c);
                }
            }
        }
        if (items.isEmpty()) {
            JLabel empty = new JLabel("<html>" + Resources.getString("properties.empty") + "</html>");
            empty.setForeground(ThemeColors.secondaryText(ThemeColors.background()));
            c.weightx = 1;
            c.insets = new Insets(2 * GAP, 2 * GAP, GAP, GAP);
            form.add(empty, c);
        }
        c.gridy++;
        c.weighty = 1;
        form.add(new JLabel(), c);
        form.revalidate();
        form.repaint();
    }

    private void addTitle(Group group, GridBagConstraints c) {
        JLabel title = new JLabel(Resources.getString(group.key));
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        c.gridy++;
        c.gridx = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        c.insets = new Insets(2 * GAP, 2 * GAP, GAP, GAP);
        form.add(title, c);
        c.gridwidth = 1;
    }

    private void addRow(PropertyEditorItem item, GridBagConstraints c) {
        c.gridy++;
        c.gridx = 0;
        c.weightx = 0;
        c.insets = new Insets(1, 2 * GAP, 1, GAP);
        item.label.setPreferredSize(new Dimension(LABEL_WIDTH, item.label.getPreferredSize().height));
        item.label.setMinimumSize(item.label.getPreferredSize());
        form.add(item.label, c);
        c.gridx = 1;
        c.weightx = 1;
        c.insets = new Insets(1, 0, 1, GAP);
        item.component.setPreferredSize(new Dimension(1, item.component.getPreferredSize().height));
        form.add(item.component, c);
    }

    public PropertyEditorItem getItem(int index) {
        if (index < liste.size()) {
            return liste.get(index);
        } else {
            return null;
        }
    }

    public void addItem(String label, Object value, double min, double max, boolean editable) {
        addItem(Group.SETTINGS, label, value, min, max, editable);
    }

    private void addItem(Group group, String label, Object value, double min, double max, boolean editable) {
        if (vmobject == null || vmobject.owner == null) {
            return;
        }
        boolean loading = vmobject.owner.isLoading();
        if (!loading && vmobject.owner.frameCircuit != null && !locked) {
            liste.add(new PropertyEditorItem(this.mode, group, vmobject, element, frame, label, value, min, max,
                    editable));
        }
    }

    /** Always as wide as the visible area. */
    private static final class Form extends JPanel implements Scrollable {

        private static final int UNIT = 20;

        private Form() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return UNIT;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(UNIT, visible.height - UNIT);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getPreferredSize().height < getParent().getHeight();
        }
    }
}
