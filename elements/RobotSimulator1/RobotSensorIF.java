//*****************************************************************************
//* What the floor of the RobotCanvas elements reports about the robot.       *
//*                                                                           *
//* Only compiled classes of this file were delivered, in                     *
//* RobotSimulatorI.jar. This source is rebuilt from them.                    *
//*                                                                           *
//* Based on MyOpenLab by Carmelo Salafia, http://www.myopenlab.de            *
//*                                                                           *
//* This program is free software: you can redistribute it and/or modify      *
//* it under the terms of the GNU General Public License as published by      *
//* the Free Software Foundation, either version 3 of the License, or         *
//* (at your option) any later version.                                       *
//* http://www.gnu.org/licenses/                                              *
//*****************************************************************************

package RobotSimulator1;

public interface RobotSensorIF
{
  void robotSensor0Changed(int value);

  void robotSensor1Changed(int value);

  void robotSensor2Changed(int value);

  void robotPositionChanged(int x, int y, double angle);

  void robotMoving(boolean value);
}
