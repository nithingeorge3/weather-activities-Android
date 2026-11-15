# Data mapping — Phase 3

CityDto.toDomain maps absent country to an empty string and preserves nullable
region/time zone. ForecastResponseDto.toDomain checks all seven weather array
lengths against time before mapping by index. Inconsistent data throws
InconsistentForecastDataException with the iOS error message.
Nulls, input order and all returned days are preserved; the existing use case
owns the first-seven-days scoring limit. No presentation formatting belongs here.
