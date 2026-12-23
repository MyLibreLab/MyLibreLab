/* Thermostat with an I2C sensor and a display for the Arduino Uno (GPL-3.0-or-later).
 *
 *   A4, A5     I2C: temperature sensor DS1621, address 0x48, internal pull-ups
 *   D12, D11   display HD44780, 16x2: RS and E (RW is connected to ground)
 *   D5..D2     display: D4..D7
 *   D13        relay of the heating, on below the setpoint
 *   D0/D1      UART, 38400 baud: a line T=<1/10 degree>,S=<1/10 degree>,H=<heating>,E=<error> every 100 ms
 *              command: S<1/10 degree> and a line feed changes the setpoint
 *
 * avr-gcc -mmcu=atmega328p -DF_CPU=16000000UL -Os -o thermostat.elf thermostat.c
 */
#include <avr/interrupt.h>
#include <avr/io.h>
#include <stdint.h>
#include <util/delay.h>

#define SENSOR 0x90
#define LCD_RS (1 << PB4)
#define LCD_E (1 << PB3)
#define HYSTERESIS 5

static volatile uint8_t ticks;

ISR(TIMER0_COMPA_vect) { ++ticks; }

/* ---------------------------------------------------------------- I2C */
/* Every step has a limit, so a missing sensor doesn't stop the thermostat. */
static uint8_t i2c_step(uint8_t control) {
    uint16_t limit = 10000;
    TWCR = control | (1 << TWINT) | (1 << TWEN);
    while (!(TWCR & (1 << TWINT)) && --limit) {}
    return TWSR & 0xF8;
}

static uint8_t i2c_start(uint8_t address) {
    i2c_step(1 << TWSTA);
    TWDR = address;
    uint8_t state = i2c_step(0);
    return state == 0x18 || state == 0x40;
}

static void i2c_write(uint8_t value) {
    TWDR = value;
    i2c_step(0);
}

static void i2c_stop(void) { TWCR = (1 << TWINT) | (1 << TWEN) | (1 << TWSTO); _delay_us(20); }

static uint8_t start_sensor(void) {
    uint8_t found = i2c_start(SENSOR);
    i2c_write(0xEE);                                          /* convert continuously */
    i2c_stop();
    return found;
}

/* Returns 1/10 degree in value and false if there is no sensor. */
static uint8_t read_sensor(int16_t *value) {
    if (!i2c_start(SENSOR)) { i2c_stop(); return 0; }
    i2c_write(0xAA);
    if (!i2c_start(SENSOR | 1)) { i2c_stop(); return 0; }
    i2c_step(1 << TWEA);
    int8_t degrees = (int8_t)TWDR;
    i2c_step(0);
    *value = degrees * 10 + (TWDR & 0x80 ? 5 : 0);
    i2c_stop();
    return 1;
}

/* ------------------------------------------------------------ display */
static void lcd_nibble(uint8_t value, uint8_t rs) {
    uint8_t pins = 0;
    for (uint8_t i = 0; i < 4; ++i) if (value & (0x10 << i)) pins |= (uint8_t)(1 << (PD5 - i));
    PORTD = pins;
    PORTB = (uint8_t)((PORTB & ~LCD_RS) | rs);
    PORTB |= LCD_E;
    _delay_us(1);
    PORTB &= (uint8_t)~LCD_E;
    _delay_us(1);
}

static void lcd_send(uint8_t value, uint8_t rs) {
    lcd_nibble(value, rs);
    lcd_nibble((uint8_t)(value << 4), rs);
    _delay_us(45);
}

static void lcd_start(void) {
    _delay_ms(50);
    for (uint8_t i = 0; i < 3; ++i) { lcd_nibble(0x30, 0); _delay_ms(5); }
    lcd_nibble(0x20, 0);
    _delay_us(45);
    lcd_send(0x28, 0);                                        /* 4 bits, 2 lines */
    lcd_send(0x0C, 0);                                        /* display on */
    lcd_send(0x01, 0);
    _delay_ms(2);
    lcd_send(0x06, 0);
}

static void lcd_text(uint8_t line, const char *text) {
    lcd_send(line ? 0xC0 : 0x80, 0);
    while (*text) lcd_send((uint8_t)*text++, LCD_RS);
}

/* --------------------------------------------------------------- text */
static char *decimal(char *out, int16_t tenths) {
    uint16_t value = tenths < 0 ? -tenths : tenths;
    out[0] = tenths < 0 ? '-' : ' ';
    out[1] = value >= 100 ? '0' + value / 100 % 10 : ' ';
    out[2] = '0' + value / 10 % 10;
    out[3] = '.';
    out[4] = '0' + value % 10;
    return out + 5;
}

static void put(char c) {
    while (!(UCSR0A & (1 << UDRE0))) {}
    UDR0 = (uint8_t)c;
}

static void put_field(char key, int16_t value, char end) {
    char digits[5];
    uint8_t n = 0;
    uint16_t left = value < 0 ? -value : value;
    put(key);
    put('=');
    if (value < 0) put('-');
    do { digits[n++] = (char)('0' + left % 10); left /= 10; } while (left);
    while (n) put(digits[--n]);
    put(end);
}

int main(void) {
    int16_t temperature = 0, setpoint = 210, number = -1;
    uint8_t heating = 0, found = 0, cycle = 0;

    DDRD = (1 << PD2) | (1 << PD3) | (1 << PD4) | (1 << PD5);
    DDRB = (1 << PB5) | LCD_RS | LCD_E;
    PORTC = (1 << PC4) | (1 << PC5);                          /* pull-ups for I2C */
    TWBR = 72;                                                /* 100 kHz */
    TCCR0A = 1 << WGM01;                                      /* 1 ms */
    TCCR0B = (1 << CS01) | (1 << CS00);
    OCR0A = 249;
    TIMSK0 = 1 << OCIE0A;
    UBRR0 = 25;                                               /* 38400 baud */
    UCSR0B = (1 << RXEN0) | (1 << TXEN0);
    lcd_start();
    start_sensor();
    sei();

    for (;;) {
        while (UCSR0A & (1 << RXC0)) {
            char c = (char)UDR0;
            if (c == 'S') number = 0;
            else if (number >= 0 && c >= '0' && c <= '9' && number < 1000) number = number * 10 + (c - '0');
            else {
                if (c == '\n' && number >= 50 && number <= 350) setpoint = number;
                number = -1;
            }
        }
        if (ticks < 100) continue;
        ticks -= 100;
        found = read_sensor(&temperature);
        if (!found) start_sensor();
        if (!found || temperature >= setpoint) heating = 0;   /* never heat without a sensor */
        else if (temperature <= setpoint - HYSTERESIS) heating = 1;
        if (heating) PORTB |= 1 << PB5; else PORTB &= (uint8_t)~(1 << PB5);
        put_field('T', temperature, ',');
        put_field('S', setpoint, ',');
        put_field('H', heating, ',');
        put_field('E', !found, '\n');
        if (++cycle % 2) {
            char text[17] = "Room       \xDF" "C   ";
            decimal(text + 5, temperature);
            if (!found) { text[7] = '-'; text[6] = '-'; text[9] = '-'; }
            lcd_text(0, text);
        } else {
            char text[17] = "Set        \xDF" "C   ";
            decimal(text + 5, setpoint);
            text[15] = heating ? '*' : ' ';
            lcd_text(1, text);
        }
    }
}
