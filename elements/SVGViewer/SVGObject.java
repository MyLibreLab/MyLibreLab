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

import java.awt.Color;

import com.kitfox.svg.SVGElement;
import com.kitfox.svg.SVGElementException;
import com.kitfox.svg.SVGException;
import com.kitfox.svg.animation.AnimationElement;
import com.kitfox.svg.xml.StyleAttribute;

/**
 * A single object of an SVG document. See {@link SVGManager#getSVGObject(String)}.
 */
public class SVGObject
{
  private static final String ORIGINAL_TRANSFORM = "data-original-transform";

  private final SVGElement svgElement;

  SVGObject(SVGElement svgElement)
  {
    this.svgElement=svgElement;
  }

  public void setFillColor(Color color)
  {
    set("fill", AnimationElement.AT_CSS, String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue()));
  }

  public void setVisible(boolean visible)
  {
    set("visibility", AnimationElement.AT_CSS, visible ? "visible" : "hidden");
  }

  /**
   * Moves the object relative to its original position in the document. Calls do not accumulate.
   */
  public void translate(double x, double y)
  {
    try
    {
      if (!svgElement.hasAttribute(ORIGINAL_TRANSFORM, AnimationElement.AT_XML))
      {
        StyleAttribute transform = new StyleAttribute("transform");
        String original = svgElement.getPres(transform) ? transform.getStringValue() : "";
        svgElement.addAttribute(ORIGINAL_TRANSFORM, AnimationElement.AT_XML, original);
      }
      String original = svgElement.getPresAbsolute(ORIGINAL_TRANSFORM).getStringValue();
      set("transform", AnimationElement.AT_XML, ("translate("+x+","+y+") "+original).trim());
      svgElement.updateTime(0);
    } catch (SVGException ex)
    {
      System.err.println("SVGObject: could not translate "+svgElement.getId()+" : "+ex);
    }
  }

  private void set(String name, int type, String value)
  {
    try
    {
      if (svgElement.hasAttribute(name, type)) svgElement.setAttribute(name, type, value);
      else svgElement.addAttribute(name, type, value);
    } catch (SVGElementException ex)
    {
      System.err.println("SVGObject: could not set "+name+" of "+svgElement.getId()+" : "+ex);
    }
  }
}
