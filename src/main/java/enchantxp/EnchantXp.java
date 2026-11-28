package enchantxp;

import net.fabricmc.api.ModInitializer;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;

/**
 * Стол зачарований платит фиксированным числом очков опыта вместо уровней.
 * Ваниль в {@code Player.onEnchantmentPerformed} вычитает 1/2/3 уровня из {@code experienceLevel},
 * то есть на 100-м уровне третья кнопка стоит ~2172 очка, а на 30-м — 306. Здесь цена постоянная.
 */
public class EnchantXp implements ModInitializer {
	public static final String MOD_ID = "enchantxp";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static ModConfig config;

	public static ModConfig config() {
		if (config == null) {
			config = ModConfig.load();
		}
		return config;
	}

	/** Кумулятивный опыт, нужный для достижения уровня {@code level} (ванильная формула 2L+7 / 5L−38 / 9L−158). */
	public static int xpAtLevel(int level) {
		if (level <= 16) {
			return level * level + 6 * level;
		}
		if (level <= 31) {
			return (int) (2.5 * level * level - 40.5 * level + 360);
		}
		return (int) (4.5 * level * level - 162.5 * level + 2220);
	}

	/**
	 * Сколько очков опыта реально есть у игрока. {@code /xp set N levels} меняет только уровень и прогресс,
	 * {@code totalExperience} при этом остаётся старым (нулевым), поэтому берём максимум из двух источников.
	 */
	public static int availableXp(Player player) {
		int fromTriad = xpAtLevel(player.experienceLevel)
				+ Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
		return Math.max(player.totalExperience, fromTriad);
	}

	@Override
	public void onInitialize() {
		ModConfig c = config();
		LOGGER.info("EnchantXP: цена в очках опыта {} без полок, линейно до {} при {} полках и более (кнопки 1/2/3)",
				Arrays.toString(c.price_points_weak), Arrays.toString(c.price_points), c.full_bookshelves);
	}
}
