package kr.ansimzip.common.address.dto;

import java.util.List;

public record AddressSearchResponse(int totalCount, List<AddressItem> items) {}
