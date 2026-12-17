package de.gamingdoodz.familienzeit.ui.symbole

import de.gamingdoodz.familienzeit.R

// Erzeugt von werkzeuge/symbole.py – nicht von Hand ändern.
// Zeichnungen: Phosphor Icons (phosphoricons.com), MIT-Lizenz, Stil „duotone“.

/** Zuordnung der gespeicherten Emojis zu gezeichneten Symbolen. */
internal object BildsymbolTabelle {
    val ersatz: Int get() = R.drawable.sym_sparkle

    val menschen: Set<String> = setOf(
        "\ud83d\udc67",
        "\ud83d\udc66",
        "\ud83e\uddd2",
        "\ud83d\udc69",
        "\ud83d\udc68",
        "\ud83e\uddd1",
        "\ud83d\udc71\u200d\u2640",
        "\ud83d\udc71",
        "\ud83e\uddd4",
        "\ud83d\udc69\u200d\ud83e\uddb0",
        "\ud83d\udc68\u200d\ud83e\uddb1",
    )

    fun zeichnung(schluessel: String): Int? = when (schluessel) {
        "\u23f0" -> R.drawable.sym_alarm
        "\u23f3" -> R.drawable.sym_hourglass_medium
        "\u2600" -> R.drawable.sym_sun
        "\u2615" -> R.drawable.sym_coffee
        "\u2620" -> R.drawable.sym_skull
        "\u267b" -> R.drawable.sym_recycle
        "\u26a0" -> R.drawable.sym_warning
        "\u26a1" -> R.drawable.sym_lightning
        "\u26bd" -> R.drawable.sym_soccer_ball
        "\u26ea" -> R.drawable.sym_church
        "\u26fa" -> R.drawable.sym_tent
        "\u2705" -> R.drawable.sym_check_circle
        "\u2708" -> R.drawable.sym_airplane_tilt
        "\u2709" -> R.drawable.sym_envelope_simple
        "\u270f" -> R.drawable.sym_pencil_simple
        "\u2713" -> R.drawable.sym_check
        "\u2714" -> R.drawable.sym_check
        "\u2764" -> R.drawable.sym_heart
        "\u2b50" -> R.drawable.sym_star
        "\ud83c\udf08" -> R.drawable.sym_rainbow
        "\ud83c\udf19" -> R.drawable.sym_moon
        "\ud83c\udf2d" -> R.drawable.sym_hamburger
        "\ud83c\udf2e" -> R.drawable.sym_hamburger
        "\ud83c\udf2f" -> R.drawable.sym_hamburger
        "\ud83c\udf31" -> R.drawable.sym_plant
        "\ud83c\udf32" -> R.drawable.sym_tree
        "\ud83c\udf33" -> R.drawable.sym_tree
        "\ud83c\udf36" -> R.drawable.sym_pepper
        "\ud83c\udf38" -> R.drawable.sym_flower_tulip
        "\ud83c\udf3b" -> R.drawable.sym_flower
        "\ud83c\udf3f" -> R.drawable.sym_leaf
        "\ud83c\udf40" -> R.drawable.sym_clover
        "\ud83c\udf4a" -> R.drawable.sym_orange
        "\ud83c\udf4e" -> R.drawable.sym_orange_slice
        "\ud83c\udf52" -> R.drawable.sym_cherries
        "\ud83c\udf53" -> R.drawable.sym_cherries
        "\ud83c\udf54" -> R.drawable.sym_hamburger
        "\ud83c\udf55" -> R.drawable.sym_pizza
        "\ud83c\udf56" -> R.drawable.sym_fire
        "\ud83c\udf57" -> R.drawable.sym_bone
        "\ud83c\udf5a" -> R.drawable.sym_bowl_food
        "\ud83c\udf5b" -> R.drawable.sym_bowl_steam
        "\ud83c\udf5d" -> R.drawable.sym_bowl_food
        "\ud83c\udf5e" -> R.drawable.sym_bread
        "\ud83c\udf5f" -> R.drawable.sym_hamburger
        "\ud83c\udf63" -> R.drawable.sym_fish_simple
        "\ud83c\udf66" -> R.drawable.sym_ice_cream
        "\ud83c\udf6a" -> R.drawable.sym_cookie
        "\ud83c\udf6b" -> R.drawable.sym_cookie
        "\ud83c\udf70" -> R.drawable.sym_cake
        "\ud83c\udf72" -> R.drawable.sym_bowl_steam
        "\ud83c\udf73" -> R.drawable.sym_cooking_pot
        "\ud83c\udf7c" -> R.drawable.sym_baby_carriage
        "\ud83c\udf7d" -> R.drawable.sym_fork_knife
        "\ud83c\udf7e" -> R.drawable.sym_wine
        "\ud83c\udf81" -> R.drawable.sym_gift
        "\ud83c\udf82" -> R.drawable.sym_cake
        "\ud83c\udf84" -> R.drawable.sym_tree_evergreen
        "\ud83c\udf85" -> R.drawable.sym_gift
        "\ud83c\udf86" -> R.drawable.sym_shooting_star
        "\ud83c\udf88" -> R.drawable.sym_balloon
        "\ud83c\udf89" -> R.drawable.sym_confetti
        "\ud83c\udf92" -> R.drawable.sym_backpack
        "\ud83c\udf93" -> R.drawable.sym_graduation_cap
        "\ud83c\udfa4" -> R.drawable.sym_microphone_stage
        "\ud83c\udfa8" -> R.drawable.sym_palette
        "\ud83c\udfaa" -> R.drawable.sym_ticket
        "\ud83c\udfac" -> R.drawable.sym_film_slate
        "\ud83c\udfad" -> R.drawable.sym_mask_happy
        "\ud83c\udfae" -> R.drawable.sym_game_controller
        "\ud83c\udfaf" -> R.drawable.sym_target
        "\ud83c\udfb5" -> R.drawable.sym_music_note
        "\ud83c\udfb6" -> R.drawable.sym_music_notes
        "\ud83c\udfb8" -> R.drawable.sym_guitar
        "\ud83c\udfb9" -> R.drawable.sym_piano_keys
        "\ud83c\udfbb" -> R.drawable.sym_music_notes_simple
        "\ud83c\udfbe" -> R.drawable.sym_tennis_ball
        "\ud83c\udfc0" -> R.drawable.sym_basketball
        "\ud83c\udfc3" -> R.drawable.sym_person_simple_run
        "\ud83c\udfc6" -> R.drawable.sym_trophy
        "\ud83c\udfca" -> R.drawable.sym_person_simple_swim
        "\ud83c\udfd0" -> R.drawable.sym_volleyball
        "\ud83c\udfd6" -> R.drawable.sym_island
        "\ud83c\udfdb" -> R.drawable.sym_bank
        "\ud83c\udfe0" -> R.drawable.sym_house
        "\ud83c\udfe1" -> R.drawable.sym_house_line
        "\ud83c\udfe5" -> R.drawable.sym_hospital
        "\ud83c\udfe6" -> R.drawable.sym_bank
        "\ud83c\udfeb" -> R.drawable.sym_chalkboard_teacher
        "\ud83c\udfee" -> R.drawable.sym_lamp_pendant
        "\ud83c\udff0" -> R.drawable.sym_castle_turret
        "\ud83d\udc07" -> R.drawable.sym_rabbit
        "\ud83d\udc08" -> R.drawable.sym_cat
        "\ud83d\udc15" -> R.drawable.sym_dog
        "\ud83d\udc1e" -> R.drawable.sym_bug_beetle
        "\ud83d\udc1f" -> R.drawable.sym_fish
        "\ud83d\udc20" -> R.drawable.sym_fish
        "\ud83d\udc22" -> R.drawable.sym_paw_print
        "\ud83d\udc23" -> R.drawable.sym_egg
        "\ud83d\udc26" -> R.drawable.sym_bird
        "\ud83d\udc28" -> R.drawable.sym_paw_print
        "\ud83d\udc2c" -> R.drawable.sym_fish
        "\ud83d\udc2e" -> R.drawable.sym_cow
        "\ud83d\udc2f" -> R.drawable.sym_paw_print
        "\ud83d\udc30" -> R.drawable.sym_rabbit
        "\ud83d\udc31" -> R.drawable.sym_cat
        "\ud83d\udc34" -> R.drawable.sym_horse
        "\ud83d\udc35" -> R.drawable.sym_paw_print
        "\ud83d\udc36" -> R.drawable.sym_dog
        "\ud83d\udc38" -> R.drawable.sym_paw_print
        "\ud83d\udc39" -> R.drawable.sym_paw_print
        "\ud83d\udc3b" -> R.drawable.sym_paw_print
        "\ud83d\udc3c" -> R.drawable.sym_paw_print
        "\ud83d\udc3e" -> R.drawable.sym_paw_print
        "\ud83d\udc48" -> R.drawable.sym_hand_pointing
        "\ud83d\udc51" -> R.drawable.sym_crown
        "\ud83d\udc53" -> R.drawable.sym_eyeglasses
        "\ud83d\udc55" -> R.drawable.sym_t_shirt
        "\ud83d\udc5f" -> R.drawable.sym_sneaker
        "\ud83d\udc65" -> R.drawable.sym_users
        "\ud83d\udc66" -> R.drawable.sym_user
        "\ud83d\udc67" -> R.drawable.sym_user
        "\ud83d\udc68" -> R.drawable.sym_user
        "\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67" -> R.drawable.sym_users_three
        "\ud83d\udc68\u200d\ud83d\udc69\u200d\ud83d\udc67\u200d\ud83d\udc66" -> R.drawable.sym_users_four
        "\ud83d\udc68\u200d\ud83e\uddb1" -> R.drawable.sym_user
        "\ud83d\udc69" -> R.drawable.sym_user
        "\ud83d\udc69\u200d\ud83e\uddb0" -> R.drawable.sym_user
        "\ud83d\udc71" -> R.drawable.sym_user
        "\ud83d\udc71\u200d\u2640" -> R.drawable.sym_user
        "\ud83d\udc74" -> R.drawable.sym_hand_heart
        "\ud83d\udc75" -> R.drawable.sym_hand_heart
        "\ud83d\udc76" -> R.drawable.sym_baby
        "\ud83d\udc78" -> R.drawable.sym_crown
        "\ud83d\udc7b" -> R.drawable.sym_ghost
        "\ud83d\udc7d" -> R.drawable.sym_alien
        "\ud83d\udc87" -> R.drawable.sym_scissors
        "\ud83d\udc89" -> R.drawable.sym_syringe
        "\ud83d\udc8a" -> R.drawable.sym_pill
        "\ud83d\udcad" -> R.drawable.sym_cloud
        "\ud83d\udcb3" -> R.drawable.sym_credit_card
        "\ud83d\udcbc" -> R.drawable.sym_briefcase
        "\ud83d\udcc4" -> R.drawable.sym_file_text
        "\ud83d\udcc5" -> R.drawable.sym_calendar_dots
        "\ud83d\udcc6" -> R.drawable.sym_calendar
        "\ud83d\udccb" -> R.drawable.sym_clipboard_text
        "\ud83d\udccc" -> R.drawable.sym_push_pin
        "\ud83d\udccd" -> R.drawable.sym_map_pin
        "\ud83d\udccf" -> R.drawable.sym_ruler
        "\ud83d\udcd6" -> R.drawable.sym_book_open
        "\ud83d\udcda" -> R.drawable.sym_books
        "\ud83d\udcdc" -> R.drawable.sym_scroll
        "\ud83d\udcdd" -> R.drawable.sym_note_pencil
        "\ud83d\udcde" -> R.drawable.sym_phone
        "\ud83d\udcf0" -> R.drawable.sym_newspaper
        "\ud83d\udcf6" -> R.drawable.sym_wifi_high
        "\ud83d\udd01" -> R.drawable.sym_repeat
        "\ud83d\udd0b" -> R.drawable.sym_battery_full
        "\ud83d\udd0d" -> R.drawable.sym_magnifying_glass
        "\ud83d\udd0e" -> R.drawable.sym_magnifying_glass
        "\ud83d\udd11" -> R.drawable.sym_key
        "\ud83d\udd27" -> R.drawable.sym_wrench
        "\ud83d\uddd1" -> R.drawable.sym_trash
        "\ud83d\ude00" -> R.drawable.sym_smiley
        "\ud83d\ude09" -> R.drawable.sym_smiley_wink
        "\ud83d\ude0e" -> R.drawable.sym_sunglasses
        "\ud83d\ude42" -> R.drawable.sym_smiley
        "\ud83d\ude80" -> R.drawable.sym_rocket
        "\ud83d\ude82" -> R.drawable.sym_train
        "\ud83d\ude8c" -> R.drawable.sym_bus
        "\ud83d\ude91" -> R.drawable.sym_ambulance
        "\ud83d\ude93" -> R.drawable.sym_police_car
        "\ud83d\ude95" -> R.drawable.sym_taxi
        "\ud83d\ude97" -> R.drawable.sym_car_profile
        "\ud83d\ude9b" -> R.drawable.sym_truck
        "\ud83d\udea8" -> R.drawable.sym_siren
        "\ud83d\udeb2" -> R.drawable.sym_bicycle
        "\ud83d\udebd" -> R.drawable.sym_toilet
        "\ud83d\udebf" -> R.drawable.sym_shower
        "\ud83d\udec1" -> R.drawable.sym_bathtub
        "\ud83d\udecb" -> R.drawable.sym_couch
        "\ud83d\udecf" -> R.drawable.sym_bed
        "\ud83d\uded2" -> R.drawable.sym_shopping_cart_simple
        "\ud83d\udedd" -> R.drawable.sym_park
        "\ud83e\udd16" -> R.drawable.sym_robot
        "\ud83e\udd31" -> R.drawable.sym_baby
        "\ud83e\udd34" -> R.drawable.sym_crown
        "\ud83e\udd37" -> R.drawable.sym_question
        "\ud83e\udd38" -> R.drawable.sym_person_arms_spread
        "\ud83e\udd4b" -> R.drawable.sym_person_simple_tai_chi
        "\ud83e\udd50" -> R.drawable.sym_coffee
        "\ud83e\udd54" -> R.drawable.sym_cooking_pot
        "\ud83e\udd55" -> R.drawable.sym_carrot
        "\ud83e\udd56" -> R.drawable.sym_bread
        "\ud83e\udd57" -> R.drawable.sym_leaf
        "\ud83e\udd58" -> R.drawable.sym_cooking_pot
        "\ud83e\udd59" -> R.drawable.sym_hamburger
        "\ud83e\udd5a" -> R.drawable.sym_egg
        "\ud83e\udd5e" -> R.drawable.sym_cookie
        "\ud83e\udd63" -> R.drawable.sym_bowl_food
        "\ud83e\udd64" -> R.drawable.sym_pint_glass
        "\ud83e\udd66" -> R.drawable.sym_carrot
        "\ud83e\udd67" -> R.drawable.sym_pizza
        "\ud83e\udd69" -> R.drawable.sym_knife
        "\ud83e\udd6a" -> R.drawable.sym_bread
        "\ud83e\udd81" -> R.drawable.sym_paw_print
        "\ud83e\udd84" -> R.drawable.sym_sparkle
        "\ud83e\udd8a" -> R.drawable.sym_paw_print
        "\ud83e\udd8b" -> R.drawable.sym_butterfly
        "\ud83e\udd96" -> R.drawable.sym_paw_print
        "\ud83e\uddb7" -> R.drawable.sym_tooth
        "\ud83e\uddc0" -> R.drawable.sym_cheese
        "\ud83e\uddc1" -> R.drawable.sym_chef_hat
        "\ud83e\uddc3" -> R.drawable.sym_pint_glass
        "\ud83e\uddc7" -> R.drawable.sym_cookie
        "\ud83e\uddca" -> R.drawable.sym_snowflake
        "\ud83e\uddd1" -> R.drawable.sym_user
        "\ud83e\uddd1\u200d\ud83e\udd1d\u200d\ud83e\uddd1" -> R.drawable.sym_users
        "\ud83e\uddd2" -> R.drawable.sym_user
        "\ud83e\uddd4" -> R.drawable.sym_user
        "\ud83e\udde6" -> R.drawable.sym_sock
        "\ud83e\uddf3" -> R.drawable.sym_suitcase_rolling
        "\ud83e\uddf4" -> R.drawable.sym_hand_soap
        "\ud83e\uddf8" -> R.drawable.sym_puzzle_piece
        "\ud83e\uddf9" -> R.drawable.sym_broom
        "\ud83e\uddfd" -> R.drawable.sym_spray_bottle
        "\ud83e\uddfe" -> R.drawable.sym_receipt
        "\ud83e\ude70" -> R.drawable.sym_sneaker_move
        "\ud83e\ude78" -> R.drawable.sym_drop
        "\ud83e\ude7a" -> R.drawable.sym_stethoscope
        "\ud83e\ude9f" -> R.drawable.sym_spray_bottle
        "\ud83e\udea5" -> R.drawable.sym_tooth
        "\ud83e\udeb4" -> R.drawable.sym_potted_plant
        else -> null
    }
}
