package frc.robot.util;

import com.fazecast.jSerialComm.SerialPort;
import edu.wpi.first.wpilibj.DriverStation;
import edu.wpi.first.wpilibj.Timer;
import frc.robot.Constants.PicoConstants;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.littletonrobotics.junction.Logger;

/**
 * The USB link between the robot program (on the laptop) and the Raspberry Pi Pico.
 *
 * <p>Students do not need to edit this file. It plays the same role the roboRIO's FPGA and the CAN
 * bus play on the real robot: subsystems ask for "pin 7 on" or "pin 6 at 40%", and this class gets
 * the message to the hardware.
 *
 * <p>Safety rules copied from FRC:
 *
 * <ul>
 *   <li>While the robot is DISABLED, every PWM (motor power) output is forced to 0. Digital outputs
 *       like LEDs still work, just like DIO on a roboRIO.
 *   <li>The Pico turns everything off by itself if it stops hearing from us (its "watchdog").
 * </ul>
 */
public class PicoBridge {
  private static PicoBridge instance;

  /** All IO classes share one bridge, the same way all motors share one CAN bus. */
  public static PicoBridge getInstance() {
    if (instance == null) {
      instance = new PicoBridge();
    }
    return instance;
  }

  private SerialPort port;
  private final Map<Integer, Boolean> digitalOutputs = new TreeMap<>();
  private final Map<Integer, Double> pwmOutputs = new TreeMap<>();
  private final StringBuilder pending = new StringBuilder();
  private final StringBuilder received = new StringBuilder();
  private final byte[] readBuffer = new byte[256];

  private double lastRefreshTime = -1.0;
  private double lastReplyTime = -1.0;
  private double lastConnectAttemptTime = -1.0;
  private boolean wasDisabled = true;

  private PicoBridge() {
    connect();
  }

  // ---------------------------------------------------------------------------------------------
  // Called by IO classes
  // ---------------------------------------------------------------------------------------------

  /** Sets a Pico GPIO pin high (true) or low (false). */
  public void setDigital(int pin, boolean on) {
    Boolean old = digitalOutputs.put(pin, on);
    if (old == null || old != on) {
      queueDigital(pin, on);
    }
  }

  /** Sets a Pico GPIO pin to a PWM duty cycle from 0.0 (off) to 1.0 (full power). */
  public void setPwm(int pin, double duty) {
    duty = Math.max(0.0, Math.min(1.0, duty));
    Double old = pwmOutputs.put(pin, duty);
    if (old == null || Math.abs(old - duty) > 0.001) {
      queuePwm(pin, duty);
    }
  }

  /** The duty cycle actually being sent (0 while disabled). */
  public double getAppliedPwm(int pin) {
    if (DriverStation.isDisabled()) {
      return 0.0;
    }
    return pwmOutputs.getOrDefault(pin, 0.0);
  }

  /** True if the Pico has answered recently. */
  public boolean isConnected() {
    return lastReplyTime >= 0
        && Timer.getFPGATimestamp() - lastReplyTime < PicoConstants.connectionTimeoutSec;
  }

  // ---------------------------------------------------------------------------------------------
  // Called once per loop from Robot.robotPeriodic(), AFTER the CommandScheduler runs
  // ---------------------------------------------------------------------------------------------

  public void periodic() {
    double now = Timer.getFPGATimestamp();
    boolean disabled = DriverStation.isDisabled();

    // Lost the USB connection? Try again once per second.
    if (port == null || !port.isOpen()) {
      if (now - lastConnectAttemptTime > 1.0) {
        connect();
      }
      logStatus();
      return;
    }

    // Enable/disable changed: resend motor outputs so the new rule applies right away
    if (disabled != wasDisabled) {
      for (var entry : pwmOutputs.entrySet()) {
        queuePwm(entry.getKey(), entry.getValue());
      }
      wasDisabled = disabled;
    }

    // Every refreshPeriodSec, resend everything and ask "are you there?"
    if (now - lastRefreshTime > PicoConstants.refreshPeriodSec) {
      for (var entry : digitalOutputs.entrySet()) {
        queueDigital(entry.getKey(), entry.getValue());
      }
      for (var entry : pwmOutputs.entrySet()) {
        queuePwm(entry.getKey(), entry.getValue());
      }
      pending.append("H\n");
      lastRefreshTime = now;
    }

    flush();
    readReplies(now);
    logStatus();
  }

  // ---------------------------------------------------------------------------------------------
  // Internals
  // ---------------------------------------------------------------------------------------------

  private void queueDigital(int pin, boolean on) {
    pending.append("D ").append(pin).append(' ').append(on ? 1 : 0).append('\n');
  }

  private void queuePwm(int pin, double duty) {
    double sent = DriverStation.isDisabled() ? 0.0 : duty;
    String dutyText = String.format(Locale.US, "%.3f", sent);
    pending.append("P ").append(pin).append(' ').append(dutyText).append('\n');
  }

  private void flush() {
    if (pending.length() == 0) {
      return;
    }
    byte[] bytes = pending.toString().getBytes(StandardCharsets.US_ASCII);
    int written = port.writeBytes(bytes, bytes.length);
    pending.setLength(0);
    if (written < 0) {
      DriverStation.reportWarning("PicoBridge: write failed, will reconnect", false);
      port.closePort();
    }
  }

  private void readReplies(double now) {
    int available = port.bytesAvailable();
    while (available > 0) {
      int n = port.readBytes(readBuffer, Math.min(available, readBuffer.length));
      if (n <= 0) {
        break;
      }
      received.append(new String(readBuffer, 0, n, StandardCharsets.US_ASCII));
      available -= n;
    }
    int newline;
    while ((newline = received.indexOf("\n")) >= 0) {
      String line = received.substring(0, newline).trim();
      received.delete(0, newline + 1);
      if (line.equals("OK")) {
        lastReplyTime = now;
      } else if (!line.isEmpty()) {
        Logger.recordOutput("Pico/LastMessage", line);
      }
    }
  }

  private void connect() {
    lastConnectAttemptTime = Timer.getFPGATimestamp();
    SerialPort found = null;

    if (!PicoConstants.portName.isEmpty()) {
      found = SerialPort.getCommPort(PicoConstants.portName);
    } else {
      for (SerialPort candidate : SerialPort.getCommPorts()) {
        if (candidate.getVendorID() == PicoConstants.usbVendorId) {
          found = candidate;
          break;
        }
      }
    }

    if (found == null) {
      DriverStation.reportWarning(
          "PicoBridge: no Pico found. Plug it in, or set PicoConstants.portName.", false);
      return;
    }

    found.setComPortParameters(
        PicoConstants.baudRate, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
    found.setComPortTimeouts(SerialPort.TIMEOUT_NONBLOCKING, 0, 0);
    if (found.openPort()) {
      found.setDTR(); // the Pico only talks back once DTR is set
      port = found;
      lastRefreshTime = -1.0; // force a full resend right away
      System.out.println("PicoBridge: connected on " + found.getSystemPortName());
    } else {
      DriverStation.reportWarning(
          "PicoBridge: could not open "
              + found.getSystemPortName()
              + ". Is Thonny still connected to it?",
          false);
    }
  }

  private void logStatus() {
    Logger.recordOutput("Pico/Connected", isConnected());
    Logger.recordOutput("Pico/Port", port == null ? "none" : port.getSystemPortName());
  }
}
