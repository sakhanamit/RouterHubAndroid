package com.routerhub.network

import java.util.Locale

/**
 * Stage 2: Organizationally Unique Identifier (OUI) extraction and hardware vendor database.
 */
object OuiVendorDatabase {

    /**
     * Extracts the normalized 6-character uppercase OUI prefix (e.g. "8EE178") from a MAC address,
     * or returns null if the MAC address is invalid.
     */
    fun extractOui(mac: String?): String? {
        if (mac.isNullOrBlank()) return null
        val clean = mac.replace(":", "").replace("-", "").replace(".", "").trim().uppercase(Locale.ROOT)
        if (clean.length < 6) return null
        val oui = clean.substring(0, 6)
        return if (oui.all { it in '0'..'9' || it in 'A'..'F' }) oui else null
    }

    /**
     * Returns true if the MAC address has the locally-administered bit (U/L bit) set,
     * indicating a randomized/private MAC address.
     */
    fun isLocallyAdministered(mac: String?): Boolean {
        val oui = extractOui(mac) ?: return false
        val firstByte = oui.substring(0, 2).toIntOrNull(16) ?: return false
        return (firstByte and 0x02) != 0
    }

    private val ouiMap: Map<String, String> = mapOf(
        // TP-Link
        "8EE178" to "TP-Link", "00F361" to "TP-Link", "90DE80" to "TP-Link", "50D4F7" to "TP-Link",
        "C006C3" to "TP-Link", "E848B8" to "TP-Link", "B04E26" to "TP-Link", "AC84C6" to "TP-Link",
        "D807B6" to "TP-Link", "14EBB6" to "TP-Link", "30B5C2" to "TP-Link", "001D0F" to "TP-Link",
        "002127" to "TP-Link", "0023CD" to "TP-Link", "002586" to "TP-Link", "002719" to "TP-Link",
        "10FEED" to "TP-Link", "18A6F7" to "TP-Link", "1C3BF3" to "TP-Link", "3C46D8" to "TP-Link",
        "54E6FC" to "TP-Link", "60E327" to "TP-Link", "645601" to "TP-Link", "704F57" to "TP-Link",
        "74DA38" to "TP-Link", "7844FD" to "TP-Link", "8416F9" to "TP-Link", "98DE8A" to "TP-Link",
        "A0F3C1" to "TP-Link", "C46E1F" to "TP-Link", "CC3429" to "TP-Link", "E4D332" to "TP-Link",
        "EC086B" to "TP-Link", "F4F26D" to "TP-Link", "B4B024" to "TP-Link", "5CE91E" to "TP-Link",
        "28285D" to "TP-Link", "6C5AB0" to "TP-Link", "AC15A2" to "TP-Link",

        // OnePlus, Oppo, Realme
        "948701" to "OnePlus / Oppo / Realme", "98ED85" to "OnePlus / Oppo / Realme",
        "9CFCE8" to "OnePlus / Oppo / Realme", "A4EB34" to "OnePlus / Oppo / Realme",
        "AC3E6B" to "OnePlus / Oppo / Realme", "C4AD34" to "OnePlus / Oppo / Realme",
        "CC785C" to "OnePlus / Oppo / Realme", "DC85DE" to "OnePlus / Oppo / Realme",
        "E4B805" to "OnePlus / Oppo / Realme", "F83880" to "OnePlus / Oppo / Realme",
        "F86B12" to "OnePlus / Oppo / Realme", "0C41E9" to "OnePlus / Oppo / Realme",
        "20C9D0" to "OnePlus / Oppo / Realme", "2C598A" to "OnePlus / Oppo / Realme",
        "482CBD" to "OnePlus / Oppo / Realme", "4C79BA" to "OnePlus / Oppo / Realme",
        "608334" to "OnePlus / Oppo / Realme", "6CD146" to "OnePlus / Oppo / Realme",
        "70DF2F" to "OnePlus / Oppo / Realme", "745A00" to "OnePlus / Oppo / Realme",
        "74667F" to "OnePlus / Oppo / Realme", "788CF8" to "OnePlus / Oppo / Realme",
        "84C7EA" to "OnePlus / Oppo / Realme", "8C7B9D" to "OnePlus / Oppo / Realme",
        "B83765" to "OnePlus / Oppo / Realme", "BCA58B" to "OnePlus / Oppo / Realme",

        // Vivo / iQOO
        "00755C" to "Vivo / iQOO", "040E3C" to "Vivo / iQOO", "20AB37" to "Vivo / iQOO",
        "3438B7" to "Vivo / iQOO", "38563D" to "Vivo / iQOO", "543A7C" to "Vivo / iQOO",
        "64136C" to "Vivo / iQOO", "78923C" to "Vivo / iQOO", "88797E" to "Vivo / iQOO",
        "904CE5" to "Vivo / iQOO", "C444CD" to "Vivo / iQOO", "D86375" to "Vivo / iQOO",
        "E45A2E" to "Vivo / iQOO", "E8E8B7" to "Vivo / iQOO", "F4CB52" to "Vivo / iQOO",

        // Xiaomi, Redmi, Poco
        "009EC8" to "Xiaomi / Redmi", "04CF8C" to "Xiaomi / Redmi", "0C1DAF" to "Xiaomi / Redmi",
        "14F65A" to "Xiaomi / Redmi", "185936" to "Xiaomi / Redmi", "2082C0" to "Xiaomi / Redmi",
        "286C07" to "Xiaomi / Redmi", "34800D" to "Xiaomi / Redmi", "50642B" to "Xiaomi / Redmi",
        "7811DC" to "Xiaomi / Redmi", "18C04E" to "Xiaomi / Redmi", "24E6BA" to "Xiaomi / Redmi",
        "2C18AE" to "Xiaomi / Redmi", "38A4ED" to "Xiaomi / Redmi", "48875A" to "Xiaomi / Redmi",
        "584498" to "Xiaomi / Redmi", "64CC22" to "Xiaomi / Redmi", "687258" to "Xiaomi / Redmi",
        "7451BA" to "Xiaomi / Redmi", "84F3EB" to "Xiaomi / Redmi", "88C397" to "Xiaomi / Redmi",
        "8CBEBE" to "Xiaomi / Redmi", "A47733" to "Xiaomi / Redmi", "B0E235" to "Xiaomi / Redmi",
        "BCF2AF" to "Xiaomi / Redmi", "C02AC4" to "Xiaomi / Redmi", "D4619D" to "Xiaomi / Redmi",
        "DC6DCD" to "Xiaomi / Redmi", "E4AAEC" to "Xiaomi / Redmi", "F01898" to "Xiaomi / Redmi",
        "F4F5DB" to "Xiaomi / Redmi",

        // Samsung
        "0007AB" to "Samsung", "001247" to "Samsung", "001599" to "Samsung", "001632" to "Samsung",
        "0018AF" to "Samsung", "002454" to "Samsung", "002637" to "Samsung", "34145F" to "Samsung",
        "5001D9" to "Samsung", "5492BE" to "Samsung", "60AF6D" to "Samsung", "8425DB" to "Samsung",
        "88329B" to "Samsung", "90187C" to "Samsung", "946372" to "Samsung", "980D2E" to "Samsung",
        "A0821F" to "Samsung", "AC5F3E" to "Samsung", "B479A7" to "Samsung", "C0B658" to "Samsung",
        "CC07AB" to "Samsung", "D0176A" to "Samsung", "DC7144" to "Samsung", "E47C01" to "Samsung",
        "F47B5E" to "Samsung",

        // Apple
        "000393" to "Apple", "000502" to "Apple", "0017F2" to "Apple", "0019E3" to "Apple",
        "001B63" to "Apple", "001CB3" to "Apple", "001D4F" to "Apple", "F0766F" to "Apple",
        "F099BF" to "Apple", "F40F24" to "Apple", "F41BA1" to "Apple", "F431C3" to "Apple",
        "F434F0" to "Apple", "F437B7" to "Apple", "1040F3" to "Apple", "109ADD" to "Apple",
        "1499E2" to "Apple", "183451" to "Apple", "1C5CF2" to "Apple", "20EE28" to "Apple",
        "280B5C" to "Apple", "34AB37" to "Apple", "38F9D3" to "Apple", "406C8F" to "Apple",
        "48D705" to "Apple", "50BC96" to "Apple", "54E43A" to "Apple", "600308" to "Apple",
        "647033" to "Apple", "70DEE2" to "Apple", "787B8A" to "Apple", "80B03D" to "Apple",
        "8866A5" to "Apple", "9027E4" to "Apple", "98B8E3" to "Apple", "A03BFB" to "Apple",
        "A4C361" to "Apple", "ACBC32" to "Apple", "B418D1" to "Apple", "BC5436" to "Apple",
        "C0847D" to "Apple", "C869CD" to "Apple", "D023DB" to "Apple", "DC2B61" to "Apple",
        "E06678" to "Apple", "E8802E" to "Apple", "F02765" to "Apple",

        // Huawei / Honor
        "001861" to "Huawei / Honor", "001E10" to "Huawei / Honor", "002568" to "Huawei / Honor",
        "18B430" to "Huawei / Honor", "34CE00" to "Huawei / Honor", "44650D" to "Huawei / Honor",
        "50F5DA" to "Huawei / Honor", "546009" to "Huawei / Honor", "702C1F" to "Huawei / Honor",
        "A4C494" to "Huawei / Honor", "C8377B" to "Huawei / Honor", "D07AEC" to "Huawei / Honor",
        "E0191D" to "Huawei / Honor", "E468A3" to "Huawei / Honor", "F4C479" to "Huawei / Honor",
        "786A89" to "Huawei / Honor", "80B686" to "Huawei / Honor", "885395" to "Huawei / Honor",
        "9C28BF" to "Huawei / Honor", "A08CF8" to "Huawei / Honor", "B43052" to "Huawei / Honor",
        "BCC7DA" to "Huawei / Honor",

        // Espressif (IoT)
        "240AC4" to "Espressif (Smart Home/IoT)", "30AEA4" to "Espressif (Smart Home/IoT)",
        "A4CF12" to "Espressif (Smart Home/IoT)", "B4E62D" to "Espressif (Smart Home/IoT)",
        "BCDDC2" to "Espressif (Smart Home/IoT)", "D8A01D" to "Espressif (Smart Home/IoT)",
        "DC4F22" to "Espressif (Smart Home/IoT)", "E868E7" to "Espressif (Smart Home/IoT)",
        "246F28" to "Espressif (Smart Home/IoT)", "24B2DE" to "Espressif (Smart Home/IoT)",
        "308398" to "Espressif (Smart Home/IoT)", "3C71BF" to "Espressif (Smart Home/IoT)",
        "40F520" to "Espressif (Smart Home/IoT)", "4827E2" to "Espressif (Smart Home/IoT)",
        "4C7525" to "Espressif (Smart Home/IoT)", "5443B2" to "Espressif (Smart Home/IoT)",
        "5C497D" to "Espressif (Smart Home/IoT)", "68C63A" to "Espressif (Smart Home/IoT)",
        "70039F" to "Espressif (Smart Home/IoT)", "7C87CE" to "Espressif (Smart Home/IoT)",
        "840D8E" to "Espressif (Smart Home/IoT)", "84CC88" to "Espressif (Smart Home/IoT)",
        "943CC6" to "Espressif (Smart Home/IoT)", "94B97E" to "Espressif (Smart Home/IoT)",
        "94E686" to "Espressif (Smart Home/IoT)", "A0764E" to "Espressif (Smart Home/IoT)",
        "A47B9D" to "Espressif (Smart Home/IoT)", "B0A732" to "Espressif (Smart Home/IoT)",
        "C4DD57" to "Espressif (Smart Home/IoT)", "CC50E3" to "Espressif (Smart Home/IoT)",
        "D4D4DA" to "Espressif (Smart Home/IoT)", "E09806" to "Espressif (Smart Home/IoT)",
        "EC6260" to "Espressif (Smart Home/IoT)", "EC94CB" to "Espressif (Smart Home/IoT)",

        // Tuya Smart
        "10D561" to "Tuya (Smart IoT)", "1869D8" to "Tuya (Smart IoT)", "383262" to "Tuya (Smart IoT)",
        "708976" to "Tuya (Smart IoT)", "7CF666" to "Tuya (Smart IoT)", "84E342" to "Tuya (Smart IoT)",
        "A09208" to "Tuya (Smart IoT)", "C03E48" to "Tuya (Smart IoT)", "D4A651" to "Tuya (Smart IoT)",
        "68572D" to "Tuya (Smart IoT)",

        // Google / Nest
        "3C5AB4" to "Google / Nest", "94103E" to "Google / Nest", "D86C63" to "Google / Nest",
        "3C8D20" to "Google / Nest", "001A11" to "Google / Nest", "48D6D5" to "Google / Nest",
        "641666" to "Google / Nest", "E4F042" to "Google / Nest", "F88FCA" to "Google / Nest",

        // Amazon Echo / Fire TV
        "FCA183" to "Amazon Echo / FireTV", "747548" to "Amazon Echo / FireTV",
        "6837E9" to "Amazon Echo / FireTV", "50DCE7" to "Amazon Echo / FireTV",
        "40B4CD" to "Amazon Echo / FireTV", "00FC8B" to "Amazon Echo / FireTV",
        "38F73D" to "Amazon Echo / FireTV", "68545A" to "Amazon Echo / FireTV",
        "8871E5" to "Amazon Echo / FireTV", "AC63BE" to "Amazon Echo / FireTV",
        "CC40D0" to "Amazon Echo / FireTV", "ACCCFC" to "Amazon Echo / FireTV",

        // Motorola
        "C85895" to "Motorola", "141AA3" to "Motorola", "1C56FE" to "Motorola",
        "34BB26" to "Motorola", "40786A" to "Motorola", "4480EB" to "Motorola",
        "60BEB5" to "Motorola", "64B310" to "Motorola", "84100D" to "Motorola",
        "9068C3" to "Motorola", "A470D6" to "Motorola", "B07994" to "Motorola",
        "CC61E5" to "Motorola", "D463C6" to "Motorola", "E4907E" to "Motorola",
        "F4F524" to "Motorola", "F8E079" to "Motorola",

        // Sony / PlayStation
        "30F9ED" to "Sony / PlayStation", "00041F" to "Sony / PlayStation", "0013A9" to "Sony / PlayStation",
        "0015C1" to "Sony / PlayStation", "0019C5" to "Sony / PlayStation", "001DBA" to "Sony / PlayStation",
        "0024BE" to "Sony / PlayStation", "080046" to "Sony / PlayStation", "709E29" to "Sony / PlayStation",
        "7C1E52" to "Sony / PlayStation", "AC9B0A" to "Sony / PlayStation", "F8461C" to "Sony / PlayStation",

        // Microsoft / Xbox
        "00059A" to "Microsoft / Xbox", "0012F0" to "Microsoft / Xbox", "00155D" to "Microsoft / Xbox",
        "001DD8" to "Microsoft / Xbox", "7085C2" to "Microsoft / Xbox", "DCB4C4" to "Microsoft / Xbox",
        "281878" to "Microsoft / Xbox", "485073" to "Microsoft / Xbox", "5882A8" to "Microsoft / Xbox",
        "985FD3" to "Microsoft / Xbox", "C83F26" to "Microsoft / Xbox",

        // LG TV
        "001F6B" to "LG Smart TV", "0026E2" to "LG Smart TV", "10F1F2" to "LG Smart TV",
        "203DB0" to "LG Smart TV", "344DFA" to "LG Smart TV", "40B034" to "LG Smart TV",
        "58A2B5" to "LG Smart TV", "64995D" to "LG Smart TV", "70288B" to "LG Smart TV",
        "88366C" to "LG Smart TV", "98D6F7" to "LG Smart TV", "A823FE" to "LG Smart TV",
        "B4E62A" to "LG Smart TV", "CC2D8C" to "LG Smart TV", "E85B5B" to "LG Smart TV",

        // HP / Printers
        "0001E6" to "HP Printer / Device", "000400" to "HP Printer / Device", "000802" to "HP Printer / Device",
        "000BDB" to "HP Printer / Device", "000E7F" to "HP Printer / Device", "001083" to "HP Printer / Device",
        "00110A" to "HP Printer / Device", "001279" to "HP Printer / Device", "001438" to "HP Printer / Device",
        "001708" to "HP Printer / Device", "0018FE" to "HP Printer / Device", "001A4B" to "HP Printer / Device",
        "001CC4" to "HP Printer / Device", "001E0B" to "HP Printer / Device", "00215A" to "HP Printer / Device",
        "002264" to "HP Printer / Device", "00237D" to "HP Printer / Device", "002481" to "HP Printer / Device",
        "0025B3" to "HP Printer / Device", "10604B" to "HP Printer / Device", "1458D0" to "HP Printer / Device",
        "18A958" to "HP Printer / Device", "3C4A92" to "HP Printer / Device", "705A0F" to "HP Printer / Device",
        "9C8E99" to "HP Printer / Device", "A45D36" to "HP Printer / Device", "F4308B" to "HP Printer / Device",

        // Dell, Lenovo, Intel
        "00065B" to "Dell PC / Laptop", "000874" to "Dell PC / Laptop", "001143" to "Dell PC / Laptop",
        "00123F" to "Dell PC / Laptop", "001372" to "Dell PC / Laptop", "001422" to "Dell PC / Laptop",
        "0015C5" to "Dell PC / Laptop", "0016F0" to "Dell PC / Laptop", "00188B" to "Dell PC / Laptop",
        "0019B9" to "Dell PC / Laptop", "001A6B" to "Dell PC / Laptop", "001C23" to "Dell PC / Laptop",
        "001D09" to "Dell PC / Laptop", "001E4F" to "Dell PC / Laptop", "002170" to "Dell PC / Laptop",
        "002219" to "Dell PC / Laptop", "0023AE" to "Dell PC / Laptop", "0024E8" to "Dell PC / Laptop",
        "002564" to "Dell PC / Laptop", "14FE72" to "Dell PC / Laptop", "180373" to "Dell PC / Laptop",
        "1866DA" to "Dell PC / Laptop", "24B6FD" to "Dell PC / Laptop", "3417EB" to "Dell PC / Laptop",
        "44A842" to "Dell PC / Laptop", "5CF9DD" to "Dell PC / Laptop", "74867A" to "Dell PC / Laptop",
        "847BEB" to "Dell PC / Laptop", "989096" to "Dell PC / Laptop", "B8AC6F" to "Dell PC / Laptop",
        "BC305B" to "Dell PC / Laptop", "D4BE09" to "Dell PC / Laptop", "E454E8" to "Dell PC / Laptop",
        "F01FAF" to "Dell PC / Laptop", "F8BC12" to "Dell PC / Laptop",

        "0012FE" to "Lenovo PC / Laptop", "0021CC" to "Lenovo PC / Laptop", "002618" to "Lenovo PC / Laptop",
        "081196" to "Lenovo PC / Laptop", "28D244" to "Lenovo PC / Laptop", "305A3A" to "Lenovo PC / Laptop",
        "482C6A" to "Lenovo PC / Laptop", "54EE75" to "Lenovo PC / Laptop", "60D9A0" to "Lenovo PC / Laptop",
        "70723C" to "Lenovo PC / Laptop", "80000B" to "Lenovo PC / Laptop", "902B34" to "Lenovo PC / Laptop",
        "A41194" to "Lenovo PC / Laptop", "B888E3" to "Lenovo PC / Laptop", "C85B76" to "Lenovo PC / Laptop",
        "E09467" to "Lenovo PC / Laptop", "EC8EB5" to "Lenovo PC / Laptop",

        "0013E8" to "Intel PC / Laptop", "0024D7" to "Intel PC / Laptop", "BCDE77" to "Intel PC / Laptop",
        "40167E" to "Intel PC / Laptop", "4851B7" to "Intel PC / Laptop", "680571" to "Intel PC / Laptop",
        "8086F2" to "Intel PC / Laptop", "A0C589" to "Intel PC / Laptop", "A434D9" to "Intel PC / Laptop",
        "B49691" to "Intel PC / Laptop", "E4029B" to "Intel PC / Laptop", "EC63D7" to "Intel PC / Laptop",

        // Netgear, D-Link, ASUS, Tenda, Mercusys, Cisco, Linksys, Ubiquiti, MikroTik
        "0014D1" to "Netgear", "00226B" to "Netgear", "0026F2" to "Netgear", "204E7F" to "Netgear",
        "2C3033" to "Netgear", "E0469A" to "Netgear", "C40415" to "Netgear", "000FB5" to "Netgear",
        "04A151" to "Netgear", "100C6B" to "Netgear", "288088" to "Netgear", "4494FC" to "Netgear",
        "6C3B6B" to "Netgear", "841B5E" to "Netgear", "9C3DCF" to "Netgear", "A00460" to "Netgear",
        "B03956" to "Netgear", "C0FFD4" to "Netgear", "E4F4C6" to "Netgear",

        "002688" to "D-Link", "001E58" to "D-Link", "E0D55E" to "D-Link", "B0C554" to "D-Link",
        "7062B8" to "D-Link", "00055D" to "D-Link", "000D88" to "D-Link", "001195" to "D-Link",
        "001346" to "D-Link", "0015E9" to "D-Link", "00179A" to "D-Link", "00195B" to "D-Link",
        "001B11" to "D-Link", "001CF0" to "D-Link", "0022B0" to "D-Link", "14D64D" to "D-Link",
        "1C7EE5" to "D-Link", "28107B" to "D-Link", "340804" to "D-Link", "78542E" to "D-Link",
        "9094E4" to "D-Link", "A0AB1B" to "D-Link", "B8A386" to "D-Link", "C0A0BB" to "D-Link",
        "CCB255" to "D-Link",

        "000C43" to "ASUS", "04D4C4" to "ASUS", "107B44" to "ASUS", "14DDA9" to "ASUS",
        "2C4D54" to "ASUS", "38D547" to "ASUS", "0015F2" to "ASUS", "0018F3" to "ASUS",
        "001A92" to "ASUS", "001BFC" to "ASUS", "001D60" to "ASUS", "001E8C" to "ASUS",
        "002215" to "ASUS", "002354" to "ASUS", "00248C" to "ASUS", "08606E" to "ASUS",
        "086266" to "ASUS", "10BF48" to "ASUS", "1831BF" to "ASUS", "20CF30" to "ASUS",
        "3085A9" to "ASUS", "50465D" to "ASUS", "54A050" to "ASUS", "60A44C" to "ASUS",
        "704D7B" to "ASUS", "74D02B" to "ASUS", "88D7F6" to "ASUS", "90E6BA" to "ASUS",
        "AC220B" to "ASUS", "BC107B" to "ASUS", "D850E6" to "ASUS", "E03F49" to "ASUS",

        "00B00C" to "Tenda Router", "0495E6" to "Tenda Router", "502B73" to "Tenda Router",
        "C83A35" to "Tenda Router", "E865D4" to "Tenda Router",
        "3460F9" to "Mercusys Router", "7405A5" to "Mercusys Router", "D46E0E" to "Mercusys Router",

        "000142" to "Cisco", "000143" to "Cisco", "0001C7" to "Cisco", "0001C9" to "Cisco",
        "000164" to "Cisco", "000216" to "Cisco", "000217" to "Cisco", "00024A" to "Cisco",
        "00024B" to "Cisco", "0002FD" to "Cisco", "0003FD" to "Cisco", "00044D" to "Cisco",
        "00049F" to "Cisco", "000531" to "Cisco", "000573" to "Cisco", "000628" to "Cisco",
        "000652" to "Cisco", "00070E" to "Cisco", "000750" to "Cisco", "00077D" to "Cisco",
        "000784" to "Cisco", "000785" to "Cisco", "0007B3" to "Cisco",

        "00045A" to "Linksys", "000625" to "Linksys", "000C41" to "Linksys", "000E08" to "Linksys",
        "000E35" to "Linksys", "000F66" to "Linksys", "001150" to "Linksys", "001217" to "Linksys",
        "001310" to "Linksys", "0014BF" to "Linksys", "0016B6" to "Linksys", "001839" to "Linksys",
        "0018F8" to "Linksys", "001A70" to "Linksys", "001C10" to "Linksys", "001D7E" to "Linksys",

        "00156D" to "Ubiquiti UniFi", "002722" to "Ubiquiti UniFi", "0418D6" to "Ubiquiti UniFi",
        "18E829" to "Ubiquiti UniFi", "24A43C" to "Ubiquiti UniFi", "44D9E7" to "Ubiquiti UniFi",
        "60E32B" to "Ubiquiti UniFi", "68D79A" to "Ubiquiti UniFi", "70A741" to "Ubiquiti UniFi",
        "7483C2" to "Ubiquiti UniFi", "788A20" to "Ubiquiti UniFi", "802AA8" to "Ubiquiti UniFi",
        "94F7AD" to "Ubiquiti UniFi", "AC8BA9" to "Ubiquiti UniFi", "B4FBE4" to "Ubiquiti UniFi",
        "DC9FDB" to "Ubiquiti UniFi",

        "000C42" to "MikroTik", "2C56DC" to "MikroTik", "488F5A" to "MikroTik", "4C5E0C" to "MikroTik",
        "64D154" to "MikroTik", "744D28" to "MikroTik", "B869F4" to "MikroTik", "D4CA6D" to "MikroTik",
        "E48D8C" to "MikroTik",

        // Printers, Audio, Lighting, Storage, SBC, Streaming
        "000085" to "Canon Printer", "001E8F" to "Canon Printer", "180C1A" to "Canon Printer",
        "70820E" to "Canon Printer", "84BA3B" to "Canon Printer", "A4EE57" to "Canon Printer",
        "B40C25" to "Canon Printer", "D8492F" to "Canon Printer",

        "008077" to "Brother Printer", "001BA9" to "Brother Printer", "30055C" to "Brother Printer",
        "40B076" to "Brother Printer", "80691A" to "Brother Printer",

        "000048" to "Epson Printer", "0021B7" to "Epson Printer", "0026AB" to "Epson Printer",
        "28C68E" to "Epson Printer", "44D244" to "Epson Printer", "64EB8C" to "Epson Printer",
        "AC1702" to "Epson Printer", "B46BF9" to "Epson Printer",

        "000E58" to "Sonos Audio", "08FBAE" to "Sonos Audio", "48A6B8" to "Sonos Audio",
        "5C026E" to "Sonos Audio", "5C648E" to "Sonos Audio", "7828CA" to "Sonos Audio",
        "949F3E" to "Sonos Audio", "B8E937" to "Sonos Audio",

        "001788" to "Philips Hue", "ECB5FA" to "Philips Hue",
        "001132" to "Synology NAS",
        "00089B" to "QNAP NAS", "245EBE" to "QNAP NAS",
        "B827EB" to "Raspberry Pi", "DCA632" to "Raspberry Pi", "E45F01" to "Raspberry Pi",
        "28CDC1" to "Raspberry Pi", "D83ADD" to "Raspberry Pi",
        "000D4B" to "Roku Streaming Device", "20F543" to "Roku Streaming Device",
        "84EA99" to "Roku Streaming Device", "B0A737" to "Roku Streaming Device",
        "DC3A5E" to "Roku Streaming Device"
    )

    /**
     * Queries the OUI vendor database for the given MAC address.
     */
    fun lookupVendor(mac: String?, isGateway: Boolean = false): String {
        val oui = extractOui(mac) ?: return "Unknown"
        val knownVendor = ouiMap[oui]
        return when {
            knownVendor != null -> knownVendor
            isGateway -> "Gateway Router"
            isLocallyAdministered(mac) -> "Smartphone / PC (Private MAC)"
            else -> "Network Client"
        }
    }
}
