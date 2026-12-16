package frc.robot;

import edu.wpi.first.wpilibj2.command.Command;
import edu.wpi.first.wpilibj2.command.Commands;
import edu.wpi.first.wpilibj2.command.button.CommandXboxController;

public class RobotContainer {
  // Subsystems

  // Controller
  private final CommandXboxController driverController = new CommandXboxController(0);

  public RobotContainer() {
    switch (Constants.currentMode) {
      case PICO:
        // Laptop + Pico: real hardware IO
        break;

      case SIM:
        // No hardware: sim IO
        break;

      case REAL:
        // roboRIO: FRC hardware IO
      default:
        // Replay: empty IO
        break;
    }

    configureButtonBindings();
  }

  private void configureButtonBindings() {}

  public Command getAutonomousCommand() {
    return Commands.none();
  }
}
