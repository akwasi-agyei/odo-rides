package com.amalitech.training.odorides.settlement;

sealed interface Trip permits StandardTrip, PoolTrip {
    String driver();
}
