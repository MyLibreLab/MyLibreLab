//*****************************************************************************
//* Element of MyLibreLab Library                                             *
//*                                                                           *
//* Copyright (C) 2026  MyLibreLab                                            *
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
//*****************************************************************************
package SVGViewer;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.nio.file.Files;

import com.kitfox.svg.SVGDiagram;
import com.kitfox.svg.SVGElement;
import com.kitfox.svg.SVGException;
import com.kitfox.svg.SVGUniverse;

/**
 * Paints an SVG document whose objects can be modified by their id. Used by LEDs, buttons, switches, 7-segment displays
 * and image elements. Rendering is done by svgSalamander.
 */
public class SVGManager
{
  private SVGDiagram diagram;

  public void loadFromFile(String fileName)
  {
    try
    {
      loadFromString(new String(Files.readAllBytes(new File(fileName).toPath()), "UTF-8"));
    } catch (IOException ex)
    {
      diagram=null;
      System.err.println("SVGManager: could not read "+fileName+" : "+ex);
    }
  }

  public void loadFromString(String xml)
  {
    diagram=null;
    if (xml==null || xml.trim().isEmpty()) return;

    // Every manager has its own universe: documents are modified and must not be shared between elements.
    SVGUniverse universe = new SVGUniverse();
    URI uri = universe.loadSVG(new StringReader(xml), "svg");
    if (uri!=null) diagram=universe.getDiagram(uri);
    if (diagram!=null) diagram.setIgnoringClipHeuristic(true);
  }

  /**
   * Returns the object with the given id or null if there is no such object.
   */
  public SVGObject getSVGObject(String id)
  {
    SVGElement svgElement = diagram==null ? null : diagram.getElement(id);
    return svgElement==null ? null : new SVGObject(svgElement);
  }

  /**
   * Paints the document stretched to the given size.
   */
  public void paint(Graphics2D g, int width, int height)
  {
    if (diagram==null || width<=0 || height<=0) return;

    Rectangle2D view = diagram.getViewRect();
    if (view.getWidth()<=0 || view.getHeight()<=0) return;

    Graphics2D g2 = (Graphics2D)g.create();
    try
    {
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.scale(width/view.getWidth(), height/view.getHeight());
      g2.translate(-view.getX(), -view.getY());
      diagram.render(g2);
    } catch (SVGException ex)
    {
      System.err.println("SVGManager: could not paint : "+ex);
    } finally
    {
      g2.dispose();
    }
  }
}
