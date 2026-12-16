# HandBot2026 Pico I/O bridge
# ---------------------------------------------------------------------------
# Copy this file to the Pico as "main.py" (Thonny: File > Save as > Raspberry Pi Pico).
# Students never edit this. It turns the Pico into a dumb "I/O board", the way the
# roboRIO's FPGA is a dumb I/O board. All the thinking happens in Java on the laptop.
#
# Commands (one per line, from the laptop):
#   D <pin> <0|1>      digital output   e.g.  D 2 1
#   P <pin> <0.0-1.0>  PWM duty cycle   e.g.  P 6 0.5
#   H                  heartbeat        Pico answers "OK"
#   X                  everything off
#
# SAFETY: if nothing arrives for WATCHDOG_MS, every output turns off by itself.
# ---------------------------------------------------------------------------

import sys
import select
import time
from machine import Pin, PWM

WATCHDOG_MS = 500
PWM_FREQ_HZ = 1000
ALLOWED_PINS = set(range(0, 23)) | {26, 27, 28}

digital_pins = {}  # pin number -> Pin
pwm_pins = {}  # pin number -> PWM

try:
    status_led = Pin("LED", Pin.OUT)  # works on Pico and Pico W
except Exception:
    status_led = None


def reply(text):
    sys.stdout.write(text + "\n")


def set_digital(pin, value):
    if pin in pwm_pins:
        pwm_pins.pop(pin).deinit()
    if pin not in digital_pins:
        digital_pins[pin] = Pin(pin, Pin.OUT)
    digital_pins[pin].value(1 if value else 0)


def set_pwm(pin, duty):
    duty = max(0.0, min(1.0, duty))
    if pin in digital_pins:
        digital_pins.pop(pin)
    if pin not in pwm_pins:
        p = PWM(Pin(pin))
        p.freq(PWM_FREQ_HZ)
        pwm_pins[pin] = p
    pwm_pins[pin].duty_u16(int(duty * 65535))


def all_off():
    for p in pwm_pins.values():
        p.duty_u16(0)
    for p in digital_pins.values():
        p.value(0)
    if status_led:
        status_led.value(0)


def handle(line):
    parts = line.split()
    if not parts:
        return
    cmd = parts[0].upper()
    try:
        if cmd == "H":
            if status_led:
                status_led.toggle()  # blinks while the laptop is talking to us
            reply("OK")
        elif cmd == "X":
            all_off()
        elif cmd in ("D", "P") and len(parts) == 3:
            pin = int(parts[1])
            if pin not in ALLOWED_PINS:
                reply("ERR bad pin " + parts[1])
            elif cmd == "D":
                set_digital(pin, int(parts[2]))
            else:
                set_pwm(pin, float(parts[2]))
        else:
            reply("ERR ? " + line)
    except ValueError:
        reply("ERR ? " + line)


poller = select.poll()
poller.register(sys.stdin, select.POLLIN)
buffer = ""
last_message = time.ticks_ms()
tripped = True
all_off()

while True:
    # Read every character that is waiting, without ever blocking
    while poller.poll(0):
        ch = sys.stdin.read(1)
        if ch == "\n":
            handle(buffer.strip())
            buffer = ""
            last_message = time.ticks_ms()
            tripped = False
        elif ch != "\r":
            buffer += ch
            if len(buffer) > 64:  # garbage protection
                buffer = ""

    # Watchdog: laptop went quiet (crashed, unplugged, paused) -> stop everything
    if not tripped and time.ticks_diff(time.ticks_ms(), last_message) > WATCHDOG_MS:
        all_off()
        tripped = True

    time.sleep_ms(1)
