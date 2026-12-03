package com.edimonitor.monitor;

import com.edimonitor.model.Alert;
import com.edimonitor.model.EdiTransaction;

import java.util.List;

public record ProcessingResult(List<EdiTransaction> transactions, List<Alert> alerts) { }
