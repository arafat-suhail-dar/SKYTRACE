package com.arafat.skytrace.data.model

enum class AircraftCategory(
    val label: String,
    val shortLabel: String,
    val examples: String
) {
    ALL("All Aircraft", "All", "Every tracked aircraft"),
    WIDEBODY("Widebody Jet", "Widebody", "B777, B787, A330, A350, A380"),
    NARROWBODY("Narrowbody Jet", "Narrowbody", "A320, A321neo, B737, B738"),
    CARGO("Cargo / Freighter", "Cargo", "B777F, B747F, A330F, MD-11F"),
    REGIONAL("Regional / Prop", "Regional", "ATR 72, Dash 8, E190, CRJ"),
    BUSINESS("Business Jet", "Bizjet", "Gulfstream, Global, Citation"),
    HELICOPTER("Helicopter", "Heli", "H145, AW139, Bell, R44"),
    LIGHT_GA("Light / General", "Light GA", "C172, PC-12, Cirrus, Piper"),
    OTHER("Other / Unclassified", "Other", "Glider, UAV, Military, Unknown")
}

data class AircraftRouteInfo(
    val callsign: String,
    val callsignIata: String?,
    val airlineName: String?,
    val airlineIcao: String?,
    val airlineIata: String?,
    val originIata: String?,
    val originIcao: String?,
    val originName: String?,
    val originCity: String?,
    val originCountry: String?,
    val originLat: Double?,
    val originLon: Double?,
    val destinationIata: String?,
    val destinationIcao: String?,
    val destinationName: String?,
    val destinationCity: String?,
    val destinationCountry: String?,
    val destinationLat: Double?,
    val destinationLon: Double?
) {
    val hasEndpoints: Boolean
        get() = !originIata.isNullOrBlank() && !destinationIata.isNullOrBlank()

    val hasCoordinates: Boolean
        get() = originLat != null && originLon != null && destinationLat != null && destinationLon != null
}

data class AircraftMetadata(
    val icao24: String,
    val registration: String? = null,
    val manufacturer: String? = null,
    val model: String? = null,
    val icaoTypeCode: String? = null,
    val operatorName: String? = null,
    val operatorCode: String? = null,
    val category: AircraftCategory = AircraftCategory.OTHER,
    val photoUrl: String? = null,
    val photoThumbUrl: String? = null,
    val photoCredit: String? = null,
    val photoPageUrl: String? = null,
    val fetchedAtMs: Long = 0L,
    val source: String? = null
) {
    val displayModel: String?
        get() = when {
            !manufacturer.isNullOrBlank() && !model.isNullOrBlank() -> {
                if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model"
            }
            !model.isNullOrBlank() -> model
            !icaoTypeCode.isNullOrBlank() -> icaoTypeCode
            else -> null
        }

    val isKnownAirframe: Boolean
        get() = !model.isNullOrBlank() || !icaoTypeCode.isNullOrBlank() || !registration.isNullOrBlank()
}

object AircraftClassifier {
    private val widebodyCodes = setOf(
        "B772", "B773", "B77W", "B77L", "B778", "B779",
        "B788", "B789", "B78X",
        "B762", "B763", "B764",
        "B741", "B742", "B743", "B744", "B748",
        "A332", "A333", "A338", "A339",
        "A342", "A343", "A345", "A346",
        "A359", "A35K", "A388", "A310", "A306", "A30B",
        "MD11", "DC10", "IL96", "IL86"
    )

    private val narrowbodyCodes = setOf(
        "A318", "A319", "A320", "A321", "A19N", "A20N", "A21N",
        "B731", "B732", "B733", "B734", "B735", "B736", "B737", "B738", "B739",
        "B37M", "B38M", "B39M", "B3XM",
        "B752", "B753", "B712", "B722",
        "MD80", "MD81", "MD82", "MD83", "MD87", "MD88", "MD90",
        "BCS1", "BCS3", "C919", "MC23", "A220", "B703"
    )

    private val cargoCodes = setOf(
        "B74F", "B74S", "B74R", "B77F", "B76F", "B75F", "B73F",
        "A30F", "A33F", "MD1F", "C17", "C130", "C30J", "A400", "AN12", "A124", "IL76", "AT7F"
    )

    private val regionalCodes = setOf(
        "AT42", "AT43", "AT45", "AT46", "AT72", "AT73", "AT75", "AT76",
        "DH8A", "DH8B", "DH8C", "DH8D", "DHC6", "DHC7",
        "E135", "E145", "E170", "E175", "E190", "E195", "E75L", "E75S", "E290", "E295",
        "CRJ1", "CRJ2", "CRJ7", "CRJ9", "CRJX",
        "SF34", "SB20", "F50", "F70", "F100", "JS41", "D328", "J328", "SU95", "B190", "SW4", "BE9L", "Q400"
    )

    private val businessCodes = setOf(
        "GLF4", "GLF5", "GLF6", "GLEX", "GL5T", "GL7T", "GA5C", "GA6C", "G280", "G150",
        "CL30", "CL35", "CL60", "LJ35", "LJ45", "LJ60", "LJ75",
        "C25A", "C25B", "C25C", "C510", "C525", "C550", "C560", "C56X", "C650", "C680", "C68A", "C700", "C750",
        "FA50", "FA7X", "FA8X", "F900", "F2TH", "E50P", "E55P", "E545", "E550",
        "H25B", "H25C", "PRM1", "PC24", "BE40", "GALX", "WW24"
    )

    private val helicopterPrefix = listOf(
        "EC", "AS3", "AS5", "AW1", "A109", "A119", "A139", "A169", "A189",
        "B06", "B40", "B41", "B42", "B50", "B47", "R22", "R44", "R66",
        "S76", "S92", "S70", "H60", "H47", "H145", "H135", "H125", "MD5", "MD6", "BK17", "BO10"
    )

    private val lightGaCodes = setOf(
        "C150", "C152", "C172", "C182", "C206", "C208", "C210", "C177", "C310", "C340", "C402", "C414", "C421",
        "PA28", "PA32", "PA34", "PA44", "PA46", "SR20", "SR22", "DA40", "DA42", "DA62",
        "PC12", "TBM7", "TBM8", "TBM9", "M20P", "M20T", "BE36", "BE58", "BE20", "BE35", "P28A", "KODI"
    )

    fun classify(
        icaoTypeCode: String?,
        model: String?,
        operatorName: String?,
        openSkyCategory: Int?
    ): AircraftCategory {
        val code = icaoTypeCode?.trim()?.uppercase().orEmpty()
        val mdl = model?.trim()?.uppercase().orEmpty()
        val op = operatorName?.trim()?.uppercase().orEmpty()

        // Cargo detection first (e.g. 777F, 747-8F, AeroLogic, FedEx, UPS, DHL, Cargolux)
        val isFreighterModel = mdl.endsWith("F") && (mdl.contains("777") || mdl.contains("747") || mdl.contains("767") || mdl.contains("757") || mdl.contains("737") || mdl.contains("330") || mdl.contains("300") || mdl.contains("MD-11") || mdl.contains("MD11"))
        val isFreighterOp = listOf("CARGO", "FREIGHT", "FEDEX", "UPS", "DHL", "AEROLOGIC", "CARGOLUX", "ATLAS AIR", "KALITTA", "NIPPON CARGO").any { op.contains(it) }
        if (code in cargoCodes || mdl.contains("FREIGHTER") || mdl.contains("BDSF") || mdl.contains("PCF") || isFreighterModel || (isFreighterOp && (code in widebodyCodes || code in narrowbodyCodes || mdl.contains("777") || mdl.contains("747") || mdl.contains("767")))) {
            return AircraftCategory.CARGO
        }

        if (code in widebodyCodes || listOf("777", "787", "767", "747", "A330", "A340", "A350", "A380", "DREAMLINER").any { mdl.contains(it) }) {
            return AircraftCategory.WIDEBODY
        }
        if (code in narrowbodyCodes || listOf("A318", "A319", "A320", "A321", "A220", "737", "757").any { mdl.contains(it) }) {
            return AircraftCategory.NARROWBODY
        }
        if (code in regionalCodes || listOf("ATR", "DASH", "EMBRAER 17", "EMBRAER 19", "E175", "E190", "CRJ", "Q400", "SAAB").any { mdl.contains(it) }) {
            return AircraftCategory.REGIONAL
        }
        if (code in businessCodes || listOf("GULFSTREAM", "CITATION", "GLOBAL ", "CHALLENGER", "FALCON", "LEARJET", "PHENOM", "PRAETOR").any { mdl.contains(it) }) {
            return AircraftCategory.BUSINESS
        }
        if (helicopterPrefix.any { code.startsWith(it) } || listOf("HELI", "ROBINSON", "SIKORSKY", "BELL ", "AIRBUS H1", "AW139", "EC135", "EC145").any { mdl.contains(it) }) {
            return AircraftCategory.HELICOPTER
        }
        if (code in lightGaCodes || listOf("CESSNA", "PIPER", "CIRRUS", "DIAMOND", "PILATUS PC-12", "TBM", "BEECH").any { mdl.contains(it) }) {
            return AircraftCategory.LIGHT_GA
        }

        // Fallback to OpenSky ADS-B Emitter Category if no type code available
        return when (openSkyCategory) {
            8 -> AircraftCategory.HELICOPTER
            6 -> AircraftCategory.WIDEBODY
            5 -> AircraftCategory.NARROWBODY
            4 -> AircraftCategory.NARROWBODY
            3 -> AircraftCategory.REGIONAL
            2 -> AircraftCategory.LIGHT_GA
            else -> AircraftCategory.OTHER
        }
    }
}
