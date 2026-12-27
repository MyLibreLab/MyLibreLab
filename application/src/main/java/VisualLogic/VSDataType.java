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

/**
 * @author Homer
 */

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Stroke;

import com.github.mylibrelab.variables.VSCluster;
import com.github.mylibrelab.variables.VSComplex;
import com.github.mylibrelab.variables.VSEnum;
import com.github.mylibrelab.variables.VSError;
import com.github.mylibrelab.variables.VSWaveform;

import VisualLogic.variables.VS1DBoolean;
import VisualLogic.variables.VS1DByte;
import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VS1DInteger;
import VisualLogic.variables.VS1DString;
import VisualLogic.variables.VS2DBoolean;
import VisualLogic.variables.VS2DByte;
import VisualLogic.variables.VS2DDouble;
import VisualLogic.variables.VS2DInteger;
import VisualLogic.variables.VS2DString;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSByte;
import VisualLogic.variables.VSCanvas;
import VisualLogic.variables.VSColor;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSFlowInfo;
import VisualLogic.variables.VSFont;
import VisualLogic.variables.VSGroup;
import VisualLogic.variables.VSImage24;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSObjRef;
import VisualLogic.variables.VSObject;
import VisualLogic.variables.VSString;

public class VSDataType {

    private static final float[] dash1 = {2.0f, 1.0f};
    private static final BasicStroke dashed1D =
            new BasicStroke(2.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 2.0f, dash1, 1.0f);
    private static final float[] dash2 = {2.0f, 1.0f};
    private static final BasicStroke dashed2D =
            new BasicStroke(3.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 1.0f, dash2, 1.0f);
    private static final BasicStroke dashedGrp =
            new BasicStroke(2.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 2.0f, dash2, 1.0f);
    private static final Stroke standard = new BasicStroke(2);

    public static VSObject createPinDataType(int dataType) {
        switch (dataType) {
            case ExternalIF.C_GROUP:
                return new VSGroup();
            case ExternalIF.C_BOOLEAN:
                return new VSBoolean();
            case ExternalIF.C_INTEGER:
                return new VSInteger();
            case ExternalIF.C_DOUBLE:
                return new VSDouble();
            case ExternalIF.C_STRING:
                return new VSString();
            case ExternalIF.C_BYTE:
                return new VSByte();
            case ExternalIF.C_COLOR:
                return new VSColor(Color.BLACK);
            case ExternalIF.C_ARRAY1D_BOOLEAN:
                return new VS1DBoolean(1);
            case ExternalIF.C_ARRAY1D_INTEGER:
                return new VS1DInteger(1);
            case ExternalIF.C_ARRAY1D_DOUBLE:
                return new VS1DDouble(1);
            case ExternalIF.C_ARRAY1D_STRING:
                return new VS1DString(1);
            case ExternalIF.C_ARRAY2D_BYTE:
                return new VS2DByte(1, 1);
            case ExternalIF.C_ARRAY2D_BOOLEAN:
                return new VS2DBoolean(1, 1);
            case ExternalIF.C_ARRAY2D_INTEGER:
                return new VS2DInteger(1, 1);
            case ExternalIF.C_ARRAY2D_DOUBLE:
                return new VS2DDouble(1, 1);
            case ExternalIF.C_ARRAY2D_STRING:
                return new VS2DString(1, 1);
            case ExternalIF.C_IMAGE:
                return new VSImage24(1, 1);
            case ExternalIF.C_ARRAY1D_BYTE:
                return new VS1DByte(1);
            case ExternalIF.C_CANVAS:
                return new VSCanvas();
            case ExternalIF.C_FONT:
                return new VSFont(new Font("Arial", Font.PLAIN, 10));
            case ExternalIF.C_FLOWINFO:
                return new VSFlowInfo();
            case ExternalIF.C_OBJECT:
                return new VSObjRef();
            case ExternalIF.C_WAVEFORM:
                return new VSWaveform();
            case ExternalIF.C_ERROR:
                return new VSError();
            case ExternalIF.C_COMPLEX:
                return new VSComplex();
            case ExternalIF.C_CLUSTER:
                return new VSCluster();
            case ExternalIF.C_ENUM:
                return new VSEnum();

            default:
                return null;
        }
    }

    public static String getPinDataType(int dataType) {
        switch (dataType) {
            case ExternalIF.C_VARIANT:
                return "VSObject";
            case ExternalIF.C_GROUP:
                return "VSGroup";
            case ExternalIF.C_BOOLEAN:
                return "VSBoolean";
            case ExternalIF.C_INTEGER:
                return "VSInteger";
            case ExternalIF.C_DOUBLE:
                return "VSDouble";
            case ExternalIF.C_STRING:
                return "VSString";
            case ExternalIF.C_BYTE:
                return "VSByte";
            case ExternalIF.C_COLOR:
                return "VSColor";
            case ExternalIF.C_ARRAY1D_BOOLEAN:
                return "VS1DBoolean";
            case ExternalIF.C_ARRAY1D_INTEGER:
                return "VS1DInteger";
            case ExternalIF.C_ARRAY1D_DOUBLE:
                return "VS1DDouble";
            case ExternalIF.C_ARRAY1D_STRING:
                return "VS1DString";
            case ExternalIF.C_ARRAY2D_BYTE:
                return "VS2DByte";
            case ExternalIF.C_ARRAY2D_BOOLEAN:
                return "VS2DBoolean";
            case ExternalIF.C_ARRAY2D_INTEGER:
                return "VS2DInteger";
            case ExternalIF.C_ARRAY2D_DOUBLE:
                return "VS2DDouble";
            case ExternalIF.C_ARRAY2D_STRING:
                return "VS2DString";
            case ExternalIF.C_IMAGE:
                return "VSImage24";
            case ExternalIF.C_ARRAY1D_BYTE:
                return "VS1DByte";
            case ExternalIF.C_CANVAS:
                return "VSCanvas";
            case ExternalIF.C_FONT:
                return "VSFont";
            case ExternalIF.C_FLOWINFO:
                return "VSFlowInfo";
            case ExternalIF.C_OBJECT:
                return "VSObjReference";
            case ExternalIF.C_WAVEFORM:
                return "VSWaveform";
            case ExternalIF.C_ERROR:
                return "VSError";
            case ExternalIF.C_COMPLEX:
                return "VSComplex";
            case ExternalIF.C_CLUSTER:
                return "VSCluster";
            case ExternalIF.C_ENUM:
                return "VSEnum";

            default:
                return "";
        }
    }

    public static String getPinDataTypeWithDefaultType(int dataType) {
        switch (dataType) {
            case ExternalIF.C_VARIANT:
                return "VSObject()";
            case ExternalIF.C_GROUP:
                return "VSGroup()";
            case ExternalIF.C_BOOLEAN:
                return "VSBoolean(false)";
            case ExternalIF.C_INTEGER:
                return "VSInteger(0)";
            case ExternalIF.C_DOUBLE:
                return "VSDouble(0.0)";
            case ExternalIF.C_STRING:
                return "VSString()";
            case ExternalIF.C_BYTE:
                return "VSByte()";
            case ExternalIF.C_COLOR:
                return "VSColor(Color.BLACK)";
            case ExternalIF.C_ARRAY1D_BOOLEAN:
                return "VS1DBoolean(1)";
            case ExternalIF.C_ARRAY1D_INTEGER:
                return "VS1DInteger(1)";
            case ExternalIF.C_ARRAY1D_DOUBLE:
                return "VS1DDouble(1)";
            case ExternalIF.C_ARRAY1D_STRING:
                return "VS1DString(1)";
            case ExternalIF.C_ARRAY2D_BYTE:
                return "VS2DByte(1,1)";
            case ExternalIF.C_ARRAY2D_BOOLEAN:
                return "VS2DBoolean(1,1)";
            case ExternalIF.C_ARRAY2D_INTEGER:
                return "VS2DInteger(1,1)";
            case ExternalIF.C_ARRAY2D_DOUBLE:
                return "VS2DDouble(1,1)";
            case ExternalIF.C_ARRAY2D_STRING:
                return "VS2DString(1,1)";
            case ExternalIF.C_IMAGE:
                return "VSImage24(1,1)";
            case ExternalIF.C_ARRAY1D_BYTE:
                return "VS1DByte(1)";
            case ExternalIF.C_CANVAS:
                return "VSCanvas()";
            case ExternalIF.C_FONT:
                return "VSFont(new Font(\"Arial\",Font.PLAIN,10))";
            case ExternalIF.C_FLOWINFO:
                return "VSFlowInfo()";
            case ExternalIF.C_OBJECT:
                return "VSObjRef()";
            case ExternalIF.C_WAVEFORM:
                return "VSWaveform()";
            case ExternalIF.C_ERROR:
                return "VSError()";
            case ExternalIF.C_COMPLEX:
                return "VSComplex()";
            case ExternalIF.C_CLUSTER:
                return "VSCluster()";
            case ExternalIF.C_ENUM:
                return "VSEnum()";

            default:
                return "";
        }
    }

    public static String[] getDataTypeList() {
        String[] list = new String[28];

        list[0] = "C_VARIANT";
        list[1] = "C_GROUP";
        list[2] = "C_BOOLEAN";
        list[3] = "C_INTEGER";
        list[4] = "C_DOUBLE";
        list[5] = "C_STRING";
        list[6] = "C_BYTE";
        list[7] = "C_ARRAY1D_BOOLEAN";
        list[8] = "C_ARRAY1D_INTEGER";
        list[9] = "C_ARRAY1D_DOUBLE";
        list[10] = "C_ARRAY1D_STRING";
        list[11] = "C_ARRAY2D_BYTE";
        list[12] = "C_ARRAY2D_BOOLEAN";
        list[13] = "C_ARRAY2D_INTEGER";
        list[14] = "C_ARRAY2D_DOUBLE";
        list[15] = "C_ARRAY2D_STRING";
        list[16] = "C_COLOR";
        list[17] = "C_IMAGE";
        list[18] = "C_ARRAY1D_BYTE";
        list[19] = "C_CANVAS";
        list[20] = "C_FONT";
        list[21] = "C_FLOWINFO";
        list[22] = "C_OBJECT";
        list[23] = "C_WAVEFORM";
        list[24] = "C_ERROR";
        list[25] = "C_COMPLEX";
        list[26] = "C_CLUSTER";
        list[27] = "C_ENUM";

        return list;
    }

    public static String getDataTypeShortCut(int dataType) {
        switch (dataType) {
            case ExternalIF.C_GROUP:
                return "grp";
            case ExternalIF.C_BOOLEAN:
                return "bol";
            case ExternalIF.C_INTEGER:
                return "int";
            case ExternalIF.C_DOUBLE:
                return "dbl";
            case ExternalIF.C_STRING:
                return "str";
            case ExternalIF.C_BYTE:
                return "byte";

            case ExternalIF.C_COLOR:
                return "col";

            case ExternalIF.C_ARRAY1D_BOOLEAN:
                return "1D.bol";
            case ExternalIF.C_ARRAY1D_INTEGER:
                return "1D.int";
            case ExternalIF.C_ARRAY1D_DOUBLE:
                return "1D.dbl";
            case ExternalIF.C_ARRAY1D_STRING:
                return "1D.str";

            case ExternalIF.C_ARRAY2D_BYTE:
                return "2D.byte";
            case ExternalIF.C_ARRAY2D_BOOLEAN:
                return "2D.bol";
            case ExternalIF.C_ARRAY2D_INTEGER:
                return "2D.int";
            case ExternalIF.C_ARRAY2D_DOUBLE:
                return "2D.dbl";
            case ExternalIF.C_ARRAY2D_STRING:
                return "2D.str";
            case ExternalIF.C_IMAGE:
                return "img";
            case ExternalIF.C_ARRAY1D_BYTE:
                return "1D.byte";
            case ExternalIF.C_CANVAS:
                return "canvas";
            case ExternalIF.C_FONT:
                return "font";
            case ExternalIF.C_FLOWINFO:
                return "Flow";
            case ExternalIF.C_OBJECT:
                return "Obj.Ref";
            case ExternalIF.C_WAVEFORM:
                return "wfm";
            case ExternalIF.C_ERROR:
                return "err";
            case ExternalIF.C_COMPLEX:
                return "cdb";
            case ExternalIF.C_CLUSTER:
                return "cls";
            case ExternalIF.C_ENUM:
                return "enm";

            default:
                return "var";
        }
    }

    public static int getDataType(VSObject obj) {
        if (obj instanceof VSGroup)
            return ExternalIF.C_GROUP;
        else if (obj instanceof VSBoolean)
            return ExternalIF.C_BOOLEAN;
        else if (obj instanceof VSInteger)
            return ExternalIF.C_INTEGER;
        else if (obj instanceof VSDouble)
            return ExternalIF.C_DOUBLE;
        else if (obj instanceof VSString)
            return ExternalIF.C_STRING;
        else if (obj instanceof VSByte)
            return ExternalIF.C_BYTE;
        else if (obj instanceof VS1DBoolean)
            return ExternalIF.C_ARRAY1D_BOOLEAN;
        else if (obj instanceof VS1DInteger)
            return ExternalIF.C_ARRAY1D_INTEGER;
        else if (obj instanceof VS1DDouble)
            return ExternalIF.C_ARRAY1D_DOUBLE;
        else if (obj instanceof VS1DString)
            return ExternalIF.C_ARRAY1D_STRING;
        else if (obj instanceof VS2DByte)
            return ExternalIF.C_ARRAY2D_BYTE;
        else if (obj instanceof VS2DBoolean)
            return ExternalIF.C_ARRAY2D_BOOLEAN;
        else if (obj instanceof VS2DInteger)
            return ExternalIF.C_ARRAY2D_INTEGER;
        else if (obj instanceof VS2DDouble)
            return ExternalIF.C_ARRAY2D_DOUBLE;
        else if (obj instanceof VS2DString)
            return ExternalIF.C_ARRAY2D_STRING;
        else if (obj instanceof VSColor)
            return ExternalIF.C_COLOR;
        else if (obj instanceof VSImage24)
            return ExternalIF.C_IMAGE;
        else if (obj instanceof VS1DByte)
            return ExternalIF.C_ARRAY1D_BYTE;
        else if (obj instanceof VSCanvas)
            return ExternalIF.C_CANVAS;
        else if (obj instanceof VSFont)
            return ExternalIF.C_FONT;
        else if (obj instanceof VSObjRef)
            return ExternalIF.C_OBJECT;
        else if (obj instanceof VSFlowInfo)
            return ExternalIF.C_FLOWINFO;
        else if (obj instanceof VSWaveform)
            return ExternalIF.C_WAVEFORM;
        else if (obj instanceof VSError)
            return ExternalIF.C_ERROR;
        else if (obj instanceof VSComplex)
            return ExternalIF.C_COMPLEX;
        else if (obj instanceof VSCluster)
            return ExternalIF.C_CLUSTER;
        else if (obj instanceof VSEnum)
            return ExternalIF.C_ENUM;
        else
            return -1;
    }

    // The colours have a contrast of at least 3 on the white circuit panel. Arrays are dashed.
    private static final Color BOOLEAN = new Color(0, 150, 0);
    private static final Color INTEGER = Color.BLUE;
    private static final Color DOUBLE = new Color(214, 118, 20);
    private static final Color STRING = new Color(214, 51, 200);
    private static final Color BYTE = new Color(150, 120, 10);
    private static final Color GROUP = new Color(0, 150, 150);
    private static final Color COLOR = new Color(12, 117, 109);
    private static final Color IMAGE = new Color(252, 58, 131);
    private static final Color CANVAS = new Color(52, 158, 31);
    private static final Color FONT = new Color(128, 128, 128);
    private static final Color FLOW_INFO = new Color(20, 160, 20);
    private static final Color OBJECT = new Color(0, 158, 120);
    private static final Color WAVEFORM = new Color(166, 86, 40);
    private static final Color ERROR = new Color(180, 140, 20);
    private static final Color COMPLEX = new Color(175, 95, 0);
    private static final Color CLUSTER = new Color(140, 60, 130);
    private static final Color ENUM = new Color(35, 95, 165);

    public static void setColorStrokeFromDataType(java.awt.Graphics2D g, int dataType) {
        g.setColor(getCoorFromDataType(dataType));
        g.setStroke(getStroke(dataType));
    }

    private static Stroke getStroke(int dataType) {
        switch (dataType) {
            case ExternalIF.C_GROUP:
            case ExternalIF.C_WAVEFORM:
            case ExternalIF.C_ERROR:
            case ExternalIF.C_CLUSTER:
                return dashedGrp;
            case ExternalIF.C_ARRAY1D_BOOLEAN:
            case ExternalIF.C_ARRAY1D_INTEGER:
            case ExternalIF.C_ARRAY1D_DOUBLE:
            case ExternalIF.C_ARRAY1D_STRING:
            case ExternalIF.C_ARRAY1D_BYTE:
            case ExternalIF.C_CANVAS:
            case ExternalIF.C_FLOWINFO:
                return dashed1D;
            case ExternalIF.C_ARRAY2D_BYTE:
            case ExternalIF.C_ARRAY2D_BOOLEAN:
            case ExternalIF.C_ARRAY2D_INTEGER:
            case ExternalIF.C_ARRAY2D_DOUBLE:
            case ExternalIF.C_ARRAY2D_STRING:
                return dashed2D;
            default:
                return standard;
        }
    }

    public static Color getCoorFromDataType(int dataType) {
        switch (dataType) {
            case ExternalIF.C_GROUP:
                return GROUP;
            case ExternalIF.C_BOOLEAN:
            case ExternalIF.C_ARRAY1D_BOOLEAN:
            case ExternalIF.C_ARRAY2D_BOOLEAN:
                return BOOLEAN;
            case ExternalIF.C_INTEGER:
            case ExternalIF.C_ARRAY1D_INTEGER:
            case ExternalIF.C_ARRAY2D_INTEGER:
                return INTEGER;
            case ExternalIF.C_DOUBLE:
            case ExternalIF.C_ARRAY1D_DOUBLE:
            case ExternalIF.C_ARRAY2D_DOUBLE:
                return DOUBLE;
            case ExternalIF.C_STRING:
            case ExternalIF.C_ARRAY1D_STRING:
            case ExternalIF.C_ARRAY2D_STRING:
                return STRING;
            case ExternalIF.C_BYTE:
            case ExternalIF.C_ARRAY1D_BYTE:
            case ExternalIF.C_ARRAY2D_BYTE:
                return BYTE;
            case ExternalIF.C_COLOR:
                return COLOR;
            case ExternalIF.C_IMAGE:
                return IMAGE;
            case ExternalIF.C_CANVAS:
                return CANVAS;
            case ExternalIF.C_FONT:
                return FONT;
            case ExternalIF.C_FLOWINFO:
                return FLOW_INFO;
            case ExternalIF.C_OBJECT:
                return OBJECT;
            case ExternalIF.C_WAVEFORM:
                return WAVEFORM;
            case ExternalIF.C_ERROR:
                return ERROR;
            case ExternalIF.C_COMPLEX:
                return COMPLEX;
            case ExternalIF.C_CLUSTER:
                return CLUSTER;
            case ExternalIF.C_ENUM:
                return ENUM;
            default:
                return Color.BLACK;
        }
    }
}
