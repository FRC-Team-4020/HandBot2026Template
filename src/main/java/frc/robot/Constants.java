package frc.robot;

import edu.wpi.first.wpilibj.RobotBase;

/**
 * Same idea as Robot2026's Constants: one switch decides which IO layer every subsystem gets.
 *
 * <ul>
 *   <li>REAL - running on a roboRIO (Stage 3)
 *   <li>PICO - running on the laptop, driving real LEDs/motors through a USB Pico (Stages 1-2)
 *   <li>SIM - running on the laptop with no hardware at all (homework / no Pico handy)
 *   <li>REPLAY - replaying an AdvantageKit log
 * </ul>
 */
public final class Constants {

  // NOTE: change to SIM if you do not have a Pico plugged in
  public static final Mode simMode = Mode.PICO;
  public static final Mode currentMode = RobotBase.isReal() ? Mode.REAL : simMode;

  public static enum Mode {
    REAL, // running on a real robot (roboRIO)
    PICO, // running on the laptop, hardware attached through a Raspberry Pi Pico
    SIM, // running on the laptop, no hardware
    REPLAY // replaying from a log file
  }

  // If tuningMode is true, LoggedTunableNumbers can be changed from the dashboard
  public static final boolean tuningMode = true;

  /** Settings for the USB link to the Pico. Think of the Pico as our "roboRIO I/O board". */
  public static final class PicoConstants {
    // Leave empty to auto-detect the Pico by its USB vendor ID.
    // If auto-detect fails, put the port here, e.g. "COM5" (Windows) or "/dev/ttyACM0" (Linux).
    public static final String portName = "";

    // Raspberry Pi's USB vendor ID - every Pico reports this
    public static final int usbVendorId = 0x2E8A;

    public static final int baudRate = 115200;

    // Resend every output this often, even if nothing changed. Doubles as the heartbeat.
    public static final double refreshPeriodSec = 0.25;

    // Mark the Pico as disconnected if we have not heard "OK" for this long
    public static final double connectionTimeoutSec = 1.0;
  }
}
