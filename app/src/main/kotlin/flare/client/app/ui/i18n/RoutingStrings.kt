package flare.client.app.ui.i18n

interface RoutingStrings {
    val routing_action_download: String
    val routing_badge_builtin: String
    val routing_badge_soon: String
    val routing_card_ads: String
    val routing_card_ads_desc: String
    val routing_card_cn: String
    val routing_card_cn_desc: String
    val routing_card_global: String
    val routing_card_global_desc: String
    val routing_card_media: String
    val routing_card_media_desc: String
    val routing_card_ru: String
    val routing_card_social: String
    val routing_card_social_desc: String
    val routing_desc_no_update: String
    val routing_last_update: String
    val routing_mode_block: String
    val routing_mode_direct: String
    val routing_mode_proxy: String
    val routing_mode_section: String
    val routing_mode_rules: String
    val routing_mode_rules_desc: String
    val routing_mode_global: String
    val routing_mode_global_desc: String
    val routing_mode_direct_all: String
    val routing_mode_direct_all_desc: String
    val routing_rules_section: String
    val routing_rules_hidden_hint: String
    val routing_rules_active_count: String
    val routing_preset_smart: String
    val routing_preset_reset: String
    val routing_preset_section: String
    val routing_additional_section: String
    val routing_lan_bypass: String
    val routing_lan_bypass_desc: String
    val routing_databases_section: String
    val routing_update_all: String
    val routing_update_all_short: String
    val routing_not_downloaded: String
    val routing_custom_section: String
    val routing_custom_groups_desc: String
    val routing_custom_group_count: String
    val routing_custom_group_empty: String
    val routing_custom_sets_section: String
    val routing_custom_sets_desc: String
    val routing_custom_add_set: String
    val routing_custom_name: String
    val routing_custom_name_hint: String
    val routing_custom_url: String
    val routing_custom_url_hint: String
    val routing_custom_or_file: String
    val routing_custom_pick_file: String
    val routing_custom_file_selected: String
    val routing_custom_local_file: String
    val routing_custom_untitled: String
    val routing_custom_downloaded: String
    val routing_custom_download_error: String
    val routing_custom_import_error: String
    val routing_custom_downloading: String
    val routing_custom_unsupported_file: String
    val routing_custom_invalid_rule_set: String
    val routing_custom_domains: String
    val routing_custom_ips: String
    val routing_custom_domains_hint: String
    val routing_custom_ips_hint: String
    val routing_custom_editor_hint: String
    val routing_custom_empty: String
    val routing_update_status: String
    val routing_action_download_bases: String
    val routing_direction: String
    val routing_status_downloaded: String
    val routing_status_updated: String
    val routing_success_generic: String
    val routing_update_error: String
    val routing_update_never: String
    val routing_update_success: String
    val rules_method_direct: String
    val rules_method_proxy: String
    val sites_hint: String
}

object RuRoutingStrings : RoutingStrings {
    override val routing_action_download : String = "Скачать"
    override val routing_badge_builtin : String = "Встроено"
    override val routing_badge_soon : String = "Скоро"
    override val routing_card_ads : String = "Антиреклама"
    override val routing_card_ads_desc : String = "Блокировка рекламных доменов"
    override val routing_card_cn : String = "Китай (CN)"
    override val routing_card_cn_desc : String = "Китайские сайты и IP-адреса"
    override val routing_card_global : String = "Глобальные правила"
    override val routing_card_global_desc : String = "Обход блокировок Google, YouTube и других сервисов"
    override val routing_card_media : String = "Медиа и стриминг"
    override val routing_card_media_desc : String = "YouTube, Netflix, Twitch, Disney+"
    override val routing_card_ru : String = "Россия (RU)"
    override val routing_card_social : String = "Соцсети"
    override val routing_card_social_desc : String = "Telegram, Instagram, Facebook, TikTok"
    override val routing_desc_no_update : String = "Не требует обновления"
    override val routing_last_update : String = "%s"
    override val routing_mode_block : String = "Блок"
    override val routing_mode_direct : String = "Напрямую"
    override val routing_mode_proxy : String = "Прокси"
    override val routing_mode_section : String = "Режим работы"
    override val routing_mode_rules : String = "По правилам"
    override val routing_mode_rules_desc : String = "Трафик распределяется по включённым правилам ниже"
    override val routing_mode_global : String = "Глобально"
    override val routing_mode_global_desc : String = "Весь трафик идёт через VPN-сервер, правила не применяются"
    override val routing_mode_direct_all : String = "Напрямую"
    override val routing_mode_direct_all_desc : String = "Трафик идёт напрямую, VPN используется только для подключения"
    override val routing_rules_section : String = "Правила маршрутизации"
    override val routing_rules_hidden_hint : String = "Правила применяются только в режиме «По правилам»"
    override val routing_rules_active_count : String = "Включено %d из %d"
    override val routing_preset_smart : String = "Умный обход"
    override val routing_preset_reset : String = "Сбросить"
    override val routing_preset_section : String = "Быстрая настройка"
    override val routing_additional_section : String = "Дополнительно"
    override val routing_lan_bypass : String = "Обход локальной сети"
    override val routing_lan_bypass_desc : String = "Локальные адреса и устройства в сети доступны напрямую"
    override val routing_databases_section : String = "Базы правил"
    override val routing_update_all : String = "Обновить все базы"
    override val routing_update_all_short : String = "Обновить"
    override val routing_not_downloaded : String = "Не загружено"
    override val routing_custom_section : String = "Свои правила"
    override val routing_custom_groups_desc : String = "Домены и IP-адреса, которые всегда идут в выбранном направлении"
    override val routing_custom_group_count : String = "%d записей"
    override val routing_custom_group_empty : String = "Не добавлено"
    override val routing_custom_sets_section : String = "Наборы правил"
    override val routing_custom_sets_desc : String = "Файлы .srs или .json по ссылке либо из памяти устройства"
    override val routing_custom_add_set : String = "Добавить набор правил"
    override val routing_custom_name : String = "Название"
    override val routing_custom_name_hint : String = "Например, YouTube RU"
    override val routing_custom_url : String = "Ссылка на набор"
    override val routing_custom_url_hint : String = "https://example.com/rules.srs"
    override val routing_custom_or_file : String = "или файл с устройства"
    override val routing_custom_pick_file : String = "Выбрать файл"
    override val routing_custom_file_selected : String = "Выбран файл: %s"
    override val routing_custom_local_file : String = "Локальный файл"
    override val routing_custom_untitled : String = "Свои правила"
    override val routing_custom_downloaded : String = "Набор «%s» загружен"
    override val routing_custom_download_error : String = "Не удалось загрузить «%s»: %s"
    override val routing_custom_import_error : String = "Не удалось импортировать файл: %s"
    override val routing_custom_downloading : String = "Загрузка…"
    override val routing_custom_unsupported_file : String = "Поддерживаются только файлы .srs и .json"
    override val routing_custom_invalid_rule_set : String = "Файл не является набором правил sing-box"
    override val routing_custom_domains : String = "Домены"
    override val routing_custom_ips : String = "IP-адреса и подсети"
    override val routing_custom_domains_hint : String = "example.com\nexample.org"
    override val routing_custom_ips_hint : String = "1.2.3.0/24\n2001:db8::/32"
    override val routing_custom_editor_hint : String = "Каждый домен или IP с новой строки. Домены применяются ко всем поддоменам, IP можно указывать в формате CIDR."
    override val routing_custom_empty : String = "Пока нет наборов. Добавьте ссылку на .srs/.json или файл из памяти."
    override val routing_update_status : String = "Обновлено %s"
    override val routing_action_download_bases : String = "Скачать базы"
    override val routing_direction : String = "Направление"
    override val routing_status_downloaded : String = "Правило скачано"
    override val routing_status_updated : String = "Правило обновлено"
    override val routing_success_generic : String = "Правило «%s» успешно обновлено!"
    override val routing_update_error : String = "Ошибка обновления баз!"
    override val routing_update_never : String = "Никогда"
    override val routing_update_success : String = "База правил RU успешно обновлена!"
    override val rules_method_direct : String = "Напрямую"
    override val rules_method_proxy : String = "Через прокси"
    override val sites_hint : String = "site1.com\nsite2.com"
}

object EnRoutingStrings : RoutingStrings {
    override val routing_action_download : String = "Download"
    override val routing_badge_builtin : String = "Included"
    override val routing_badge_soon : String = "Soon"
    override val routing_card_ads : String = "Anti-Ads"
    override val routing_card_ads_desc : String = "Blocking ad domains"
    override val routing_card_cn : String = "China (CN)"
    override val routing_card_cn_desc : String = "Chinese sites and IP addresses"
    override val routing_card_global : String = "Global rules"
    override val routing_card_global_desc : String = "Bypass for Google, YouTube and other services"
    override val routing_card_media : String = "Media & streaming"
    override val routing_card_media_desc : String = "YouTube, Netflix, Twitch, Disney+"
    override val routing_card_ru : String = "Russia (RU)"
    override val routing_card_social : String = "Social Networks"
    override val routing_card_social_desc : String = "Telegram, Instagram, Facebook, TikTok"
    override val routing_desc_no_update : String = "No update needed"
    override val routing_last_update : String = "%s"
    override val routing_mode_block : String = "Block"
    override val routing_mode_direct : String = "Direct"
    override val routing_mode_proxy : String = "Proxy"
    override val routing_mode_section : String = "Mode"
    override val routing_mode_rules : String = "By rules"
    override val routing_mode_rules_desc : String = "Traffic is routed by the enabled rules below"
    override val routing_mode_global : String = "Global"
    override val routing_mode_global_desc : String = "All traffic goes through the VPN server, rules are ignored"
    override val routing_mode_direct_all : String = "Direct"
    override val routing_mode_direct_all_desc : String = "Traffic goes directly, the VPN is used only for connection"
    override val routing_rules_section : String = "Routing rules"
    override val routing_rules_hidden_hint : String = "Rules are applied only in “By rules” mode"
    override val routing_rules_active_count : String = "%d of %d enabled"
    override val routing_preset_smart : String = "Smart bypass"
    override val routing_preset_reset : String = "Reset"
    override val routing_preset_section : String = "Quick setup"
    override val routing_additional_section : String = "Additional"
    override val routing_lan_bypass : String = "Bypass local network"
    override val routing_lan_bypass_desc : String = "Local addresses and network devices are accessed directly"
    override val routing_databases_section : String = "Rule databases"
    override val routing_update_all : String = "Update all databases"
    override val routing_update_all_short : String = "Update"
    override val routing_not_downloaded : String = "Not downloaded"
    override val routing_custom_section : String = "Custom rules"
    override val routing_custom_groups_desc : String = "Domains and IP addresses always routed to the selected target"
    override val routing_custom_group_count : String = "%d entries"
    override val routing_custom_group_empty : String = "Not added"
    override val routing_custom_sets_section : String = "Rule sets"
    override val routing_custom_sets_desc : String = ".srs or .json files by link or from device storage"
    override val routing_custom_add_set : String = "Add rule set"
    override val routing_custom_name : String = "Name"
    override val routing_custom_name_hint : String = "For example, YouTube RU"
    override val routing_custom_url : String = "Rule set URL"
    override val routing_custom_url_hint : String = "https://example.com/rules.srs"
    override val routing_custom_or_file : String = "or a file from device"
    override val routing_custom_pick_file : String = "Choose file"
    override val routing_custom_file_selected : String = "Selected file: %s"
    override val routing_custom_local_file : String = "Local file"
    override val routing_custom_untitled : String = "Custom rules"
    override val routing_custom_downloaded : String = "Rule set “%s” downloaded"
    override val routing_custom_download_error : String = "Failed to download “%s”: %s"
    override val routing_custom_import_error : String = "Failed to import file: %s"
    override val routing_custom_downloading : String = "Downloading…"
    override val routing_custom_unsupported_file : String = "Only .srs and .json files are supported"
    override val routing_custom_invalid_rule_set : String = "The file is not a sing-box rule set"
    override val routing_custom_domains : String = "Domains"
    override val routing_custom_ips : String = "IP addresses and subnets"
    override val routing_custom_domains_hint : String = "example.com\nexample.org"
    override val routing_custom_ips_hint : String = "1.2.3.0/24\n2001:db8::/32"
    override val routing_custom_editor_hint : String = "One domain or IP per line. Domains also match subdomains, IP addresses may be entered in CIDR format."
    override val routing_custom_empty : String = "No rule sets yet. Add a .srs/.json link or a file from storage."
    override val routing_update_status : String = "Updated %s"
    override val routing_action_download_bases : String = "Download databases"
    override val routing_direction : String = "Direction"
    override val routing_status_downloaded : String = "Rule downloaded"
    override val routing_status_updated : String = "Rule updated"
    override val routing_success_generic : String = "Rule “%s” updated successfully!"
    override val routing_update_error : String = "Failed to update rulesets!"
    override val routing_update_never : String = "Never"
    override val routing_update_success : String = "RU rulesets updated successfully!"
    override val rules_method_direct : String = "Direct"
    override val rules_method_proxy : String = "via Proxy"
    override val sites_hint : String = "site1.com\nsite2.com"
}
