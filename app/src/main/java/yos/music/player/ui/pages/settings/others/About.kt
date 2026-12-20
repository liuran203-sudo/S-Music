package yos.music.player.ui.pages.settings.others

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.blankj.utilcode.util.AppUtils
import yos.music.player.R
import yos.music.player.ui.UI
import yos.music.player.ui.navigation.popBackStackSafely
import yos.music.player.ui.pages.settings.DefaultItem
import yos.music.player.ui.pages.settings.Divider
import yos.music.player.ui.pages.settings.GroupSpacer
import yos.music.player.ui.pages.settings.LabelItem
import yos.music.player.ui.pages.settings.ListHeader
import yos.music.player.ui.pages.settings.SettingBackground
import yos.music.player.ui.pages.settings.startWeb
import yos.music.player.ui.widgets.basic.RoundColumn
import yos.music.player.ui.widgets.basic.Title

/**
 * S-Music 关于页：仅展示应用自身信息、内置音源与开源致谢。
 * 不再包含更新检测入口、Sonify 品牌横幅、开发者外链与赞赏入口。
 */
@Composable
fun About(navController: NavController) {
    val context = LocalContext.current
    val appVersion = remember { AppUtils.getAppVersionName() }

    SettingBackground {
        Title(
            title = stringResource(id = R.string.settings_others_about),
            onBack = { navController.popBackStackSafely() },
            titleHorizontalPadding = 34.5.dp,
            content = {
                item("settings") {
                    Column(Modifier.fillMaxSize()) {
                        SmusicBanner()

                        GroupSpacer()

                        ListHeader(content = stringResource(id = R.string.settings_others_about_info))
                        RoundColumn {
                            DefaultItem(
                                title = stringResource(id = R.string.app_name),
                                onClick = null,
                                desc = appVersion
                            )
                            Divider()
                            DefaultItem(
                                title = stringResource(id = R.string.smusic_about_package),
                                onClick = null,
                                desc = context.packageName
                            )
                            Divider()
                            DefaultItem(
                                title = stringResource(id = R.string.smusic_about_builtin_sources),
                                onClick = null,
                                desc = stringResource(id = R.string.smusic_about_builtin_sources_desc)
                            )
                        }

                        GroupSpacer()

                        ListHeader(content = stringResource(id = R.string.settings_others_about_developers))
                        RoundColumn {
                            LabelItem(
                                title = "Shxan",
                                desc = stringResource(id = R.string.settings_others_about_developers_yos_x),
                                leading = { ShxanAvatar() },
                            ) {
                                startWeb(url = AUTHOR_WEBSITE, context = context)
                            }
                            Divider()
                            LabelItem(
                                title = stringResource(id = R.string.smusic_about_website),
                                desc = AUTHOR_WEBSITE,
                                superLink = true,
                            ) {
                                startWeb(url = AUTHOR_WEBSITE, context = context)
                            }
                        }

                        GroupSpacer()

                        ListHeader(content = stringResource(id = R.string.settings_others_about_acknowledgements))
                        RoundColumn {
                            LabelItem(
                                title = stringResource(id = R.string.settings_others_about_acknowledgements),
                                desc = stringResource(id = R.string.settings_others_about_acknowledgements),
                            ) {
                                navController.navigate(UI.Settings.Acknowledgements)
                            }
                        }
                    }
                }
            }
        )
    }
}

/** 自绘 S-Music 品牌横幅（渐变底 + 音符图标），不使用任何外部品牌素材。 */
@Composable
private fun SmusicBanner() {
    val shape = RoundedCornerShape(18.5.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(1376f / 768f)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF4F46E5),
                        Color(0xFF7C3AED),
                        Color(0xFFDB2777),
                    )
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = size.height * 0.72f,
                center = Offset(size.width * 0.92f, size.height * 0.10f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.height * 0.55f,
                center = Offset(size.width * 0.05f, size.height * 0.95f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.height * 0.30f,
                center = Offset(size.width * 0.72f, size.height * 0.78f)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_smusic_note),
                contentDescription = "S-Music",
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(66.dp)
            )
            Spacer(Modifier.width(18.dp))
            Column {
                Text(
                    text = "S-Music",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = stringResource(id = R.string.smusic_about_banner_subtitle),
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 13.sp
                )
            }
        }
    }
}

private const val AUTHOR_AVATAR_URL =
    "https://i.mcmod.cn/user/avatar/155/1554701/1554701_1797335916_YqvC.png"
private const val AUTHOR_WEBSITE = "https://astro.liuranblog.top/"

/** 作者头像（网络加载，失败时显示圆形占位底）。 */
@Composable
private fun ShxanAvatar() {
    val context = LocalContext.current
    AsyncImage(
        model = remember(context) {
            ImageRequest.Builder(context)
                .data(AUTHOR_AVATAR_URL)
                .crossfade(true)
                .build()
        },
        contentDescription = "Shxan",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0xFF4F46E5).copy(alpha = 0.16f))
    )
}
