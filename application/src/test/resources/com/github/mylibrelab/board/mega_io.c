/* The firmware of the example UART_Panel for the Arduino Mega 2560 (GPL-3.0-or-later).
 *
 *   D2  (PE4)  button to ground, internal pull-up
 *   D13 (PB7)  LED, on while the button is pressed or after the command L1
 *   A0  (PF0)  potentiometer
 *   D11 (PB5)  PWM, duty cycle = potentiometer, RC filter in the plant
 *   D0/D1      UART, 38400 baud: a line B=<button>,A=<adc>,L=<led>,N=<count> every 20 ms
 *              commands: L0, L1 (LED), R (resets the count)
 *
 * avr-gcc -mmcu=atmega2560 -DF_CPU=16000000UL -Os -o mega_io.elf mega_io.c
 */
#include <avr/interrupt.h>
#include <avr/io.h>
#include <stdint.h>

static volatile uint8_t ticks;

ISR(TIMER0_COMPA_vect) { ++ticks; }

static void put(char c) {
    while (!(UCSR0A & (1 << UDRE0))) {}
    UDR0 = (uint8_t)c;
}

static void put_field(char key, uint16_t value, char end) {
    char digits[5];
    uint8_t n = 0;
    put(key);
    put('=');
    do { digits[n++] = (char)('0' + value % 10); value /= 10; } while (value);
    while (n) put(digits[--n]);
    put(end);
}

static uint16_t read_adc(void) {
    ADCSRA |= 1 << ADSC;
    while (ADCSRA & (1 << ADSC)) {}
    return ADC;
}

int main(void) {
    uint8_t forced = 0, command = 0;
    uint16_t count = 0;

    DDRB = (1 << PB7) | (1 << PB5);
    PORTE = 1 << PE4;                                         /* pull-up of the button */
    ADMUX = 1 << REFS0;                                       /* 5 V reference, channel 0 */
    ADCSRA = (1 << ADEN) | 7;
    TCCR1A = (1 << COM1A1) | (1 << WGM11) | (1 << WGM10);     /* 10 bit phase correct PWM */
    TCCR1B = 1 << CS10;
    TCCR0A = 1 << WGM01;                                      /* 1 ms */
    TCCR0B = (1 << CS01) | (1 << CS00);
    OCR0A = 249;
    TIMSK0 = 1 << OCIE0A;
    UBRR0 = 25;                                               /* 38400 baud */
    UCSR0B = (1 << RXEN0) | (1 << TXEN0);
    sei();

    for (;;) {
        uint8_t pressed = !(PINE & (1 << PE4));
        if (pressed || forced) PORTB |= 1 << PB7; else PORTB &= (uint8_t)~(1 << PB7);
        uint16_t adc = read_adc();
        OCR1A = adc;
        while (UCSR0A & (1 << RXC0)) {
            char c = (char)UDR0;
            if (command == 'L' && (c == '0' || c == '1')) forced = c == '1';
            if (command == 'R' && c == '\n') count = 0;
            command = (uint8_t)c;
        }
        if (ticks >= 20) {
            ticks -= 20;
            put_field('B', pressed, ',');
            put_field('A', adc, ',');
            put_field('L', (PORTB >> PB7) & 1, ',');
            put_field('N', count++, '\n');
        }
    }
}
