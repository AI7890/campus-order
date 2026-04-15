package com.xiaozhi.controller.nofity;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Disabled until signature, amount, merchant identity and idempotency checks are implemented. */
@RestController
@RequestMapping("/notify")
public class PayNotifyController {

    @PostMapping("/paySuccess")
    public ResponseEntity<Void> paySuccessNotify() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }
}
