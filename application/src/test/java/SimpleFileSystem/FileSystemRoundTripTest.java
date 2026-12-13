package SimpleFileSystem;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import VisualLogic.variables.VS1DDouble;
import VisualLogic.variables.VSBoolean;
import VisualLogic.variables.VSComboBox;
import VisualLogic.variables.VSDouble;
import VisualLogic.variables.VSInteger;
import VisualLogic.variables.VSString;

class FileSystemRoundTripTest {

    @Test
    void multiItemAndSequentialVariableSerializationPreservesSharedChannel(@TempDir Path tempDir) throws Exception {
        Path vlogic = tempDir.resolve("roundtrip.vlogic");

        VSInteger outInt = new VSInteger(42);
        VSDouble outDouble = new VSDouble(78.5);
        VSString outString = new VSString("COMFILE CHC-102WR");
        VSBoolean outBool = new VSBoolean(true);
        VS1DDouble outArray = new VS1DDouble(3);
        outArray.setValue(0, 1.25);
        outArray.setValue(1, 2.50);
        outArray.setValue(2, 3.75);
        VSComboBox outCombo = new VSComboBox();
        outCombo.addItem("CENTER");
        outCombo.addItem("CUSTOM");
        outCombo.selectedIndex = 1;

        try (FileSystemOutput fsOut = new FileSystemOutput(vlogic.toString())) {
            FileOutputStream fos1 = fsOut.addItem("Properties");
            DataOutputStream dos1 = new DataOutputStream(fos1);
            dos1.writeUTF("3.12");
            outInt.saveToStream(fos1);
            outDouble.saveToStream(fos1);
            outString.saveToStream(fos1);
            outBool.saveToStream(fos1);
            outArray.saveToStream(fos1);
            outCombo.saveToStream(fos1);
            dos1.writeUTF("TAIL_MARKER");
            fsOut.postItem();

            FileOutputStream fos2 = fsOut.addItem("CircuitPanel");
            DataOutputStream dos2 = new DataOutputStream(fos2);
            dos2.writeInt(2);
            dos2.writeUTF("PyVSM_HIL");
            fsOut.postItem();
        }

        try (FileSystemInput fsIn = new FileSystemInput(vlogic.toString())) {
            assertEquals(2L, fsIn.indexListSize());
            assertEquals("Properties", fsIn.getFileDescriptor(0).filename);
            assertEquals("CircuitPanel", fsIn.getFileDescriptor(1).filename);

            FileInputStream fis1 = fsIn.gotoItem(0);
            DataInputStream dis1 = new DataInputStream(fis1);
            assertEquals("3.12", dis1.readUTF());

            VSInteger inInt = new VSInteger();
            VSDouble inDouble = new VSDouble();
            VSString inString = new VSString();
            VSBoolean inBool = new VSBoolean();
            VS1DDouble inArray = new VS1DDouble(0);
            VSComboBox inCombo = new VSComboBox();
            inCombo.addItem("CENTER");
            inCombo.addItem("CUSTOM");

            inInt.loadFromStream(fis1);
            inDouble.loadFromStream(fis1);
            inString.loadFromStream(fis1);
            inBool.loadFromStream(fis1);
            inArray.loadFromStream(fis1);
            inCombo.loadFromStream(fis1);

            assertEquals(42, inInt.getValue());
            assertEquals(78.5, inDouble.getValue(), 1e-9);
            assertEquals("COMFILE CHC-102WR", inString.getValue());
            assertTrue(inBool.getValue());
            assertArrayEquals(new double[] {1.25, 2.50, 3.75}, inArray.getValues(), 1e-9);
            assertEquals(1, inCombo.selectedIndex);
            assertEquals("TAIL_MARKER", dis1.readUTF());

            FileInputStream fis2 = fsIn.gotoItem(1);
            DataInputStream dis2 = new DataInputStream(fis2);
            assertEquals(2, dis2.readInt());
            assertEquals("PyVSM_HIL", dis2.readUTF());
        }
    }
}
