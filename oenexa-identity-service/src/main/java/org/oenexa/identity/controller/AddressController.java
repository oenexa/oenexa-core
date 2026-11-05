package org.oenexa.identity.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.identity.dto.AddressCreationRequest;
import org.oenexa.identity.dto.AddressDto;
import org.oenexa.identity.service.AddressService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @PostMapping
    public ResponseEntity<ApiResponse<AddressDto>> createAddress(@Valid @RequestBody AddressCreationRequest request) {
        AddressDto dto = addressService.createAddress(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Address registered and verified successfully", dto));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<AddressDto>>> getAddressesByCustomer(@PathVariable("customerId") String customerId) {
        List<AddressDto> list = addressService.getAddressesByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer addresses retrieved", list));
    }
}
