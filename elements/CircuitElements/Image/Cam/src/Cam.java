//*****************************************************************************
//* Element of MyOpenLab Library                                              *
//*                                                                           *
//* Copyright (C) 2004  Carmelo Salafia (cswi@gmx.de)                         *
//*                                                                           *
//* This library is free software; you can redistribute it and/or modify      *
//* it under the terms of the GNU Lesser General Public License as published  *
//* by the Free Software Foundation; either version 2.1 of the License,       *
//* or (at your option) any later version.                                    *
//* http://www.gnu.org/licenses/lgpl.html                                     *
//*                                                                           *
//* This library is distributed in the hope that it will be useful,           *
//* but WITHOUTANY WARRANTY; without even the implied warranty of             *
//* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.                      *
//* See the GNU Lesser General Public License for more details.               *
//*                                                                           *
//* You should have received a copy of the GNU Lesser General Public License  *
//* along with this library; if not, write to the Free Software Foundation,   *
//* Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110, USA                  *
//*****************************************************************************


import VisualLogic.*;
import VisualLogic.variables.*;
import tools.*;

import java.awt.Dimension;
import java.awt.Image;
import java.awt.image.BufferedImage;

import com.github.sarxos.webcam.Webcam;


public class Cam extends JVSMain
{
  private Image image;
  private VSBoolean open;
  private VSImage24 out=new VSImage24(1,1);
  private VSInteger delay=new VSInteger(2500);
  // Name of the webcam. The default webcam is used if there is no webcam with this name.
  private VSString captureDevice=new VSString("");
  private Grabber grabber = null;

  public void onDispose()
  {
    stop();
    if (image!=null)
    {
      image.flush();
      image=null;
    }
  }


  public void paint(java.awt.Graphics g)
  {
    if (image!=null) drawImageCentred(g,image);
  }

  public void init()
  {
    initPins(0,1,0,1);
    setSize(32+24,32+4);

    initPinVisibility(false,true,false,true);

    element.jSetInnerBorderVisibility(true);

    setPin(0,ExternalIF.C_IMAGE,element.PIN_OUTPUT); // Image
    setPin(1,ExternalIF.C_BOOLEAN,element.PIN_INPUT); // open

    element.jSetPinDescription(0,"Image");
    element.jSetPinDescription(1,"Open");

    String fileName=element.jGetSourcePath()+"icon.gif";
    image=element.jLoadImage(fileName);

    element.jSetCaptionVisible(true);
    element.jSetCaption("Cam");
    setName("Cam");
  }

  public void initInputPins()
  {
    open=(VSBoolean)element.getPinInputReference(1);

    if (open==null)
    {
      open = new VSBoolean(false);
    }
  }

  public void initOutputPins()
  {
    element.setPinOutputReference(0,out);
  }

  public void stop()
  {
    if (grabber!=null)
    {
      grabber.close();
      grabber=null;
    }
  }

  public void setPropertyEditor()
  {
    element.jAddPEItem("Capture Device",captureDevice, 0,0);
    element.jAddPEItem("Start Delay",delay, 1,6000);
  }

  public void loadFromStream(java.io.FileInputStream fis)
  {
    captureDevice.loadFromStream(fis);
    delay.loadFromStream(fis);
  }

  public void saveToStream(java.io.FileOutputStream fos)
  {
    captureDevice.saveToStream(fos);
    delay.saveToStream(fos);
  }

  public void process()
  {
    if (open==null) return;

    if (!open.getValue())
    {
      stop();
    } else
    if (grabber==null)
    {
      grabber = new Grabber(captureDevice.getValue(),element,out);
      grabber.start();
    }
  }

}


/** Reads the images of a webcam until it is closed. */
class Grabber extends Thread
{
  private final String device;
  private final ExternalIF element;
  private final VSImage24 out;
  private volatile boolean closed=false;

  Grabber(String device, ExternalIF element, VSImage24 out)
  {
    super("Webcam");
    setDaemon(true);
    this.device=device;
    this.element=element;
    this.out=out;
  }

  void close()
  {
    closed=true;
  }

  private Webcam openWebcam()
  {
    Webcam webcam=null;
    for (Webcam candidate : Webcam.getWebcams())
    {
      if (candidate.getName().equals(device)) webcam=candidate;
    }
    if (webcam==null) webcam=Webcam.getDefault();
    if (webcam==null) return null;

    // The default size is the smallest one.
    Dimension largest=webcam.getViewSize();
    for (Dimension size : webcam.getViewSizes())
    {
      if (largest==null || size.width>largest.width) largest=size;
    }
    webcam.setViewSize(largest);
    webcam.open();
    return webcam;
  }

  @Override
  public void run()
  {
    Webcam webcam=null;
    try
    {
      webcam=openWebcam();
      if (webcam==null)
      {
        element.jException("Cam : no webcam found");
        return;
      }

      while (!closed)
      {
        BufferedImage img=webcam.getImage();
        if (img==null || closed) break;
        int w=img.getWidth();
        int h=img.getHeight();
        out.setPixels(img.getRGB(0,0,w,h,null,0,w),w,h);
        out.setChanged(true);
        element.notifyPin(0);
        Thread.sleep(10);
      }
    } catch (InterruptedException ex)
    {
      Thread.currentThread().interrupt();
    } catch (RuntimeException | LinkageError ex)
    {
      org.tinylog.Logger.error(ex);
      if (!closed) element.jException("Cam : "+ex);
    } finally
    {
      if (webcam!=null) webcam.close();
    }
  }

}
