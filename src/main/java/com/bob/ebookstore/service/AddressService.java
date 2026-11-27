package com.bob.ebookstore.service;

import com.bob.ebookstore.dto.AddressRequest;
import com.bob.ebookstore.dto.AddressResponse;
import com.bob.ebookstore.entity.Address;
import com.bob.ebookstore.exception.ResourceNotFoundException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.AddressRepository;
import com.bob.ebookstore.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AddressService {

    private final AddressRepository addresses;
    private final UserRepository users;
    private final DtoMapper mapper;

    @Transactional(readOnly = true)
    public List<AddressResponse> list(Long userId) {
        return addresses.findActiveByUser(userId).stream().map(mapper::toAddress).toList();
    }

    /** The first address of a user always becomes the default. */
    public AddressResponse add(Long userId, AddressRequest request) {
        Address address = new Address();
        address.setUser(users.getReferenceById(userId));
        mapper.apply(request, address);

        boolean makeDefault = Boolean.TRUE.equals(request.defaultAddress())
                || !addresses.existsByUserIdAndDeletedFalse(userId);
        if (makeDefault) {
            addresses.clearDefault(userId);
        }
        address.setDefaultAddress(makeDefault);
        return mapper.toAddress(addresses.saveAndFlush(address));
    }

    /** Past orders keep their own copy of the address, so editing it is always safe. */
    public AddressResponse update(Long userId, Long addressId, AddressRequest request) {
        Address address = addresses.findActiveByIdAndUser(addressId, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Address", addressId));
        mapper.apply(request, address);

        if (request.defaultAddress() != null) {
            if (request.defaultAddress() && !address.isDefaultAddress()) {
                addresses.clearDefault(userId);
            }
            address.setDefaultAddress(request.defaultAddress());
        }
        return mapper.toAddress(addresses.saveAndFlush(address));
    }
}
