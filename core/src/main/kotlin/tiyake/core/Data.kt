package tiyake.core

class Country(val name: String, val capital: String?, val iso: String, val region: String, val currency: String?) {
    /** The flag as an emoji: two regional-indicator letters built from the ISO code. */
    val flag: String
        get() {
            val sb = StringBuilder()
            for (ch in iso) sb.appendCodePoint(0x1F1E6 + (ch - 'A'))
            return sb.toString()
        }
}

class Element(val name: String, val symbol: String, val number: Int)

class EthRegion(val name: String, val capital: String)

object Data {
    private const val COUNTRY_TABLE = """
Algeria|Algiers|DZ|Africa|Algerian dinar
Angola|Luanda|AO|Africa|Angolan kwanza
Botswana|Gaborone|BW|Africa|Botswana pula
Cameroon|Yaoundé|CM|Africa|Central African CFA franc
Chad|N'Djamena|TD|Africa|Central African CFA franc
DR Congo|Kinshasa|CD|Africa|Congolese franc
Djibouti|Djibouti City|DJ|Africa|Djiboutian franc
Egypt|Cairo|EG|Africa|Egyptian pound
Eritrea|Asmara|ER|Africa|Eritrean nakfa
Ethiopia|Addis Ababa|ET|Africa|Ethiopian birr
Gabon|Libreville|GA|Africa|Central African CFA franc
Ghana|Accra|GH|Africa|Ghanaian cedi
Guinea|Conakry|GN|Africa|Guinean franc
Kenya|Nairobi|KE|Africa|Kenyan shilling
Libya|Tripoli|LY|Africa|Libyan dinar
Madagascar|Antananarivo|MG|Africa|Malagasy ariary
Malawi|Lilongwe|MW|Africa|Malawian kwacha
Mali|Bamako|ML|Africa|West African CFA franc
Mauritania|Nouakchott|MR|Africa|-
Morocco|Rabat|MA|Africa|Moroccan dirham
Mozambique|Maputo|MZ|Africa|Mozambican metical
Namibia|Windhoek|NA|Africa|Namibian dollar
Niger|Niamey|NE|Africa|West African CFA franc
Nigeria|Abuja|NG|Africa|Nigerian naira
Rwanda|Kigali|RW|Africa|Rwandan franc
Senegal|Dakar|SN|Africa|West African CFA franc
Sierra Leone|Freetown|SL|Africa|Sierra Leonean leone
Somalia|Mogadishu|SO|Africa|Somali shilling
South Africa|-|ZA|Africa|South African rand
South Sudan|Juba|SS|Africa|South Sudanese pound
Sudan|Khartoum|SD|Africa|Sudanese pound
Tanzania|Dodoma|TZ|Africa|Tanzanian shilling
Togo|Lomé|TG|Africa|West African CFA franc
Tunisia|Tunis|TN|Africa|Tunisian dinar
Uganda|Kampala|UG|Africa|Ugandan shilling
Zambia|Lusaka|ZM|Africa|Zambian kwacha
Zimbabwe|Harare|ZW|Africa|-
France|Paris|FR|Europe|Euro
Germany|Berlin|DE|Europe|Euro
Italy|Rome|IT|Europe|Euro
Spain|Madrid|ES|Europe|Euro
Portugal|Lisbon|PT|Europe|Euro
United Kingdom|London|GB|Europe|British pound
Ireland|Dublin|IE|Europe|Euro
Netherlands|Amsterdam|NL|Europe|Euro
Belgium|Brussels|BE|Europe|Euro
Switzerland|Bern|CH|Europe|Swiss franc
Austria|Vienna|AT|Europe|Euro
Sweden|Stockholm|SE|Europe|Swedish krona
Norway|Oslo|NO|Europe|Norwegian krone
Denmark|Copenhagen|DK|Europe|Danish krone
Finland|Helsinki|FI|Europe|Euro
Poland|Warsaw|PL|Europe|Polish zloty
Greece|Athens|GR|Europe|Euro
Russia|Moscow|RU|Europe|Russian ruble
Ukraine|Kyiv|UA|Europe|Ukrainian hryvnia
Czechia|Prague|CZ|Europe|Czech koruna
Hungary|Budapest|HU|Europe|Hungarian forint
Romania|Bucharest|RO|Europe|Romanian leu
Iceland|Reykjavik|IS|Europe|Icelandic krona
Turkey|Ankara|TR|Asia|Turkish lira
China|Beijing|CN|Asia|Chinese yuan
Japan|Tokyo|JP|Asia|Japanese yen
India|New Delhi|IN|Asia|Indian rupee
Pakistan|Islamabad|PK|Asia|Pakistani rupee
Bangladesh|Dhaka|BD|Asia|Bangladeshi taka
South Korea|Seoul|KR|Asia|South Korean won
Thailand|Bangkok|TH|Asia|Thai baht
Vietnam|Hanoi|VN|Asia|Vietnamese dong
Indonesia|-|ID|Asia|Indonesian rupiah
Philippines|Manila|PH|Asia|Philippine peso
Malaysia|Kuala Lumpur|MY|Asia|Malaysian ringgit
Saudi Arabia|Riyadh|SA|Asia|Saudi riyal
United Arab Emirates|Abu Dhabi|AE|Asia|UAE dirham
Iran|Tehran|IR|Asia|Iranian rial
Iraq|Baghdad|IQ|Asia|Iraqi dinar
Jordan|Amman|JO|Asia|Jordanian dinar
Lebanon|Beirut|LB|Asia|-
Qatar|Doha|QA|Asia|Qatari riyal
Kuwait|Kuwait City|KW|Asia|Kuwaiti dinar
Afghanistan|Kabul|AF|Asia|Afghan afghani
Nepal|Kathmandu|NP|Asia|Nepalese rupee
Kazakhstan|Astana|KZ|Asia|Kazakhstani tenge
Mongolia|Ulaanbaatar|MN|Asia|Mongolian tugrik
Singapore|Singapore|SG|Asia|Singapore dollar
Yemen|Sana'a|YE|Asia|Yemeni rial
Oman|Muscat|OM|Asia|Omani rial
United States|Washington, D.C.|US|Americas|US dollar
Canada|Ottawa|CA|Americas|Canadian dollar
Mexico|Mexico City|MX|Americas|Mexican peso
Brazil|Brasília|BR|Americas|Brazilian real
Argentina|Buenos Aires|AR|Americas|Argentine peso
Chile|Santiago|CL|Americas|Chilean peso
Colombia|Bogotá|CO|Americas|Colombian peso
Peru|Lima|PE|Americas|Peruvian sol
Venezuela|Caracas|VE|Americas|-
Cuba|Havana|CU|Americas|Cuban peso
Jamaica|Kingston|JM|Americas|Jamaican dollar
Ecuador|Quito|EC|Americas|-
Uruguay|Montevideo|UY|Americas|Uruguayan peso
Paraguay|Asunción|PY|Americas|-
Panama|Panama City|PA|Americas|-
Costa Rica|San José|CR|Americas|Costa Rican colón
Haiti|Port-au-Prince|HT|Americas|Haitian gourde
Dominican Republic|Santo Domingo|DO|Americas|Dominican peso
Australia|Canberra|AU|Oceania|Australian dollar
New Zealand|Wellington|NZ|Oceania|New Zealand dollar
Fiji|Suva|FJ|Oceania|Fijian dollar
"""

    val countries: List<Country> by lazy {
        COUNTRY_TABLE.lines().map { it.trim() }.filter { it.isNotEmpty() }.map {
            val p = it.split("|")
            Country(p[0], p[1].takeIf { c -> c != "-" }, p[2], p[3], p[4].takeIf { c -> c != "-" })
        }
    }

    val elements = listOf(
        Element("Hydrogen", "H", 1), Element("Helium", "He", 2), Element("Lithium", "Li", 3),
        Element("Carbon", "C", 6), Element("Nitrogen", "N", 7), Element("Oxygen", "O", 8),
        Element("Neon", "Ne", 10), Element("Sodium", "Na", 11), Element("Magnesium", "Mg", 12),
        Element("Aluminium", "Al", 13), Element("Silicon", "Si", 14), Element("Phosphorus", "P", 15),
        Element("Sulfur", "S", 16), Element("Chlorine", "Cl", 17), Element("Potassium", "K", 19),
        Element("Calcium", "Ca", 20), Element("Iron", "Fe", 26), Element("Copper", "Cu", 29),
        Element("Zinc", "Zn", 30), Element("Silver", "Ag", 47), Element("Tin", "Sn", 50),
        Element("Iodine", "I", 53), Element("Platinum", "Pt", 78), Element("Gold", "Au", 79),
        Element("Mercury", "Hg", 80), Element("Lead", "Pb", 82), Element("Uranium", "U", 92),
    )

    val ethRegions = listOf(
        EthRegion("Tigray", "Mekelle"),
        EthRegion("Afar", "Semera"),
        EthRegion("Amhara", "Bahir Dar"),
        EthRegion("Somali", "Jijiga"),
        EthRegion("Benishangul-Gumuz", "Asosa"),
        EthRegion("Gambela", "Gambela"),
        EthRegion("Harari", "Harar"),
        EthRegion("Sidama", "Hawassa"),
        EthRegion("South West Ethiopia", "Bonga"),
        EthRegion("Central Ethiopia", "Hosaena"),
    )

    /** Other Ethiopian places that make fair wrong answers. */
    val ethCities = listOf("Dire Dawa", "Adama", "Jimma", "Dessie", "Gondar", "Arba Minch", "Debre Markos", "Nekemte", "Axum", "Lalibela")
}
