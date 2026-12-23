/* Program of a diagram
 * Created by MyLibreLab for the PIC18F452 with a crystal of 4 MHz. Changes are lost when it is created again.
 * Compile: sdcc -mpic16 -p18f452 --std=c11 --use-non-free --pstack-model=small --nogcse program.c
 */
#include <pic18fregs.h>
#include <stdint.h>

#pragma config OSC = XT, OSCS = OFF, PWRT = ON, BOR = OFF, WDT = OFF, STVR = OFF, LVP = OFF, DEBUG = OFF

// SDCC 4.5 makes wrong code for the type _Bool, for example for a ? !b : b.
typedef uint8_t bool;
#define true 1
#define false 0

static volatile uint32_t milliseconds;
void tick(void) __interrupt(1) {
    if (PIR1bits.TMR2IF) { PIR1bits.TMR2IF = 0; milliseconds++; }
}

// Integers are limited to 32 bits like in the diagram, a division by zero gives the largest value.
// SDCC has no 64 bit numbers for this controller, so an overflow is recognised by the signs.
static int32_t edge(bool negative) { return negative ? INT32_MIN : INT32_MAX; }
static uint32_t size(int32_t v) { return v < 0 ? 0 - (uint32_t) v : (uint32_t) v; }
static int32_t add(int32_t a, int32_t b) {
    int32_t r = (int32_t) ((uint32_t) a + (uint32_t) b);
    return ((a ^ r) & (b ^ r)) < 0 ? edge(a < 0) : r;
}
static int32_t subtract(int32_t a, int32_t b) {
    int32_t r = (int32_t) ((uint32_t) a - (uint32_t) b);
    return ((a ^ b) & (a ^ r)) < 0 ? edge(a < 0) : r;
}
static int32_t multiply(int32_t a, int32_t b) {
    uint32_t x = size(a), y = size(b);
    bool negative = (a < 0) != (b < 0);
    if (x != 0 && y > (negative ? 0x80000000UL : 0x7FFFFFFFUL) / x) { return edge(negative); }
    x *= y;
    return negative ? (int32_t) (0 - x) : (int32_t) x;
}
static int32_t divide(int32_t a, int32_t b) {
    if (b == 0) { return a == 0 ? 0 : edge(a < 0); }
    return b == -1 ? subtract(0, a) : a / b;
}
static float quotient(float a, float b) { return a == 0 && b == 0 ? 0 : a / b; } // SDCC has no "not a number"
static int32_t to_int(float v) {
    return v >= 2147483648.0f ? INT32_MAX : v <= -2147483648.0f ? INT32_MIN : (int32_t) v;
}

static bool e0_3;
static bool e2_0, e2_0_last; // Half period
static uint32_t e2_0_since; static bool e2_0_active = true;
static bool e1_0;
static bool e9_0;
static bool e3_2;
static bool e3_1;
static bool e5_3;
static bool e10_0;

void main(void) {
    ADCON1 = 0x07; // all pins are digital
    LATA = 0; LATB = 0; LATC = 0; LATD = 0; LATE = 0;
    INTCON2bits.RBPU = 0; // pull-up resistors of port B on
    TRISBbits.TRISB1 = 0; // led
    PR2 = 249; T2CON = 0x05; PIE1bits.TMR2IE = 1; // 1 ms
    INTCONbits.PEIE = 1; INTCONbits.GIE = 1;
    for (;;) {
        uint32_t now;
        INTCONbits.GIE = 0; now = milliseconds; INTCONbits.GIE = 1;
        e0_3 = PORTBbits.RB0; // button
        e1_0 = !e2_0; // Invert
        e9_0 = !e0_3; // Pressed
        e3_2 = e1_0; // node
        e3_1 = e1_0; // node
        e5_3 = e3_2; // node
        e10_0 = e3_1 || e9_0; // Blinking or pressed
        LATBbits.LATB1 = e10_0; // led
        if (e5_3 != e2_0_last) { // Half period
            e2_0_last = e5_3;
            if (!e2_0_active) { e2_0_active = true; e2_0_since = now; }
        }
        if (e2_0_active && now - e2_0_since >= 250UL) {
            e2_0 = e5_3; e2_0_active = false;
        }
    }
}