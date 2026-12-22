/* Program of a diagram
 * Created by MyLibreLab for the ATmega328P at 16 MHz. Changes are lost when it is created again.
 * Compile: avr-gcc -mmcu=atmega328p -DF_CPU=16000000UL -Os -std=gnu11 program.c -o program.elf -lm
 */
#include <avr/interrupt.h>
#include <avr/io.h>
#include <math.h>
#include <stdbool.h>
#include <stdint.h>
#include <util/atomic.h>

#define UNUSED __attribute__((unused))

static volatile uint32_t milliseconds;
ISR(TIMER0_COMPA_vect) { milliseconds++; }

// Integers are limited to 32 bits like in the diagram, a division by zero gives the largest value.
UNUSED static int32_t limit(int64_t v) { return v > INT32_MAX ? INT32_MAX : v < INT32_MIN ? INT32_MIN : (int32_t) v; }
UNUSED static int32_t divide(int32_t a, int32_t b) {
    return b != 0 ? limit((int64_t) a / b) : a > 0 ? INT32_MAX : a < 0 ? INT32_MIN : 0;
}
UNUSED static int32_t to_int(float v) {
    return isnan(v) ? 0 : v >= 2147483648.0f ? INT32_MAX : v <= -2147483648.0f ? INT32_MIN : (int32_t) v;
}
UNUSED static uint8_t duty(float v) { return v >= 1 ? 255 : v > 0 ? (uint8_t) (v * 255 + 0.5f) : 0; }
UNUSED static int32_t read_adc(uint8_t channel) {
    ADMUX = (ADMUX & 0xF0) | channel;
    ADCSRA |= _BV(ADSC);
    while (ADCSRA & _BV(ADSC)) { }
    return ADC;
}

static bool e2_0, e2_0_last; // Half period
static uint32_t e2_0_since; static bool e2_0_active = true;

int main(void) {
    PORTD |= _BV(2); // button
    DDRB |= _BV(5); // led
    TCCR0A = _BV(WGM01); TCCR0B = _BV(CS01) | _BV(CS00); OCR0A = 249; TIMSK0 = _BV(OCIE0A); // 1 ms
    sei();
    for (;;) {
        uint32_t now;
        ATOMIC_BLOCK(ATOMIC_RESTORESTATE) { now = milliseconds; }
        (void) now;
        UNUSED bool e0_3 = PIND & _BV(2); // button
        UNUSED bool e1_0 = !e2_0; // Invert
        UNUSED bool e9_0 = !e0_3; // Pressed
        bool e3_2 = e1_0; // node
        bool e3_1 = e1_0; // node
        bool e5_3 = e3_2; // node
        UNUSED bool e10_0 = e3_1 || e9_0; // Blinking or pressed
        if (e10_0) PORTB |= _BV(5); else PORTB &= (uint8_t) ~_BV(5); // led
        if (e5_3 != e2_0_last) { // Half period
            e2_0_last = e5_3;
            if (!e2_0_active) { e2_0_active = true; e2_0_since = now; }
        }
        if (e2_0_active && now - e2_0_since >= 250UL) {
            e2_0 = e5_3; e2_0_active = false;
        }
    }
}
