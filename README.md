# HandBot2026 Template

## Run
1. In `Constants.java`, set `simMode` to `Mode.PICO` (Pico plugged in) or `Mode.SIM` (no hardware).
2. Run **WPILib: Simulate Robot Code** and pick the Sim GUI.
3. Drag **Keyboard 0** or a controller onto Joystick 0, then click **Teleoperated**.

## Your code goes in
- `subsystems/`
- `commands/`
- `RobotContainer.java`

## Do not edit
`Robot.java`, `Main.java`, `util/PicoBridge.java`, `pico/main.py`, `build.gradle`

## Talking to the Pico
```java
PicoBridge.getInstance().setDigital(pin, true);  // pin on / off
PicoBridge.getInstance().setPwm(pin, 0.5);       // 0.0 to 1.0
```
