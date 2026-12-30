# Attendance Calculation Engine Documentation

Implemented in `core/common/src/main/java/com/attendiq/core/common/AttendanceCalculationEngine.kt`.

## Core Formula

$$\text{Attendance \%} = \frac{A + A_{\text{base}}}{A + B + Ab + C_{\text{base}}} \times 100$$

Where:
- $A$ = Confirmed `ATTENDED` lectures
- $B$ = Confirmed `BUNKED` lectures
- $Ab$ = Confirmed `ABSENT` lectures
- $A_{\text{base}}, C_{\text{base}}$ = Optional mid-semester imported baseline counts

Strictly **excluded** from the denominator: `CANCELLED`, `RESCHEDULED`, `NOT_CONFIRMED`.

## Recovery Prediction (Classes Needed)

Given current attended $a$, conducted $c$, target fraction $t = T/100$ ($0 < t < 1$):

$$\frac{a + x}{c + x} \ge t \implies x = \max\!\left(0,\ \left\lceil \frac{t \cdot c - a}{1 - t} \right\rceil\right)$$

## Safe Bunks Calculator

$$\frac{a}{c + y} \ge t \implies y = \max\!\left(0,\ \left\lfloor \frac{a}{t} - c \right\rfloor\right)$$

## Interactive What-If Simulator

$$\text{Projected \%} = \frac{a + \text{futureAttend}}{c + \text{futureAttend} + \text{futureMiss}} \times 100$$

## Edge Cases Handled
- Zero conducted lectures → returns `AttendanceHealth.NO_DATA` (no division by zero).
- Rescheduled lecture → original marked `RESCHEDULED` (excluded), replacement tracked as linked session (zero double counting).
- Unachievable target → `isTargetAchievable = false` when `needed > remainingScheduledClasses`.
- Policy modes → `COMBINED` (weighted across total classes) vs `SEPARATE_THEORY_PRACTICAL`.
