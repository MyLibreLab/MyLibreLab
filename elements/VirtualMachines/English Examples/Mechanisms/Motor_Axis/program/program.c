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


int main(void) {
    DDRB |= _BV(1); // forward
    TCCR1A |= _BV(COM1A1);
    DDRB |= _BV(2); // reverse
    TCCR1A |= _BV(COM1B1);
    TCCR1A |= _BV(WGM10); TCCR1B = _BV(CS11) | _BV(CS10);
    ADMUX = _BV(REFS0); // reference: supply voltage
    ADCSRA = _BV(ADEN) | _BV(ADPS2) | _BV(ADPS1) | _BV(ADPS0);
    TCCR0A = _BV(WGM01); TCCR0B = _BV(CS01) | _BV(CS00); OCR0A = 249; TIMSK0 = _BV(OCIE0A); // 1 ms
    sei();
    for (;;) {
        uint32_t now;
        ATOMIC_BLOCK(ATOMIC_RESTORESTATE) { now = milliseconds; }
        (void) now;
        UNUSED int32_t e0_3 = read_adc(0); // position
        UNUSED int32_t e0_4 = read_adc(1); // target
        UNUSED float e4_0 = 4.50000000e-03f; // Duty per step
        UNUSED float e6_0 = 0.00000000e+00f; // Zero
        UNUSED float e1_0 = (float) e0_4; // Set point
        UNUSED float e2_0 = (float) e0_3; // Position
        UNUSED float e3_0 = (float) e1_0 - (float) e2_0; // Error
        UNUSED float e5_0 = (float) e3_0 * (float) e4_0; // Duty
        float e8_1 = e5_0; // node
        float e8_2 = e5_0; // node
        UNUSED float e7_0 = (float) e6_0 - (float) e8_2; // Other direction
        OCR1A = duty(e8_1); // forward
        OCR1B = duty(e7_0); // reverse
    }
}
