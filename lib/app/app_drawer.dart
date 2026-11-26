import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../core/theme/app_theme.dart';
import '../shared/widgets/glass_container.dart';

class AppDrawer extends StatelessWidget {
  const AppDrawer({super.key});

  static const List<_DrawerDestination> _destinations = <_DrawerDestination>[
    _DrawerDestination('Home', Icons.home_outlined, '/'),
    _DrawerDestination('Discover', Icons.explore_outlined, '/discover'),
    _DrawerDestination('My Library', Icons.local_library_outlined, '/library'),
    _DrawerDestination('Downloads', Icons.download_outlined, '/downloads'),
    _DrawerDestination(
      'Bookmarks',
      Icons.bookmark_border,
      '/library/bookmarks',
    ),
    _DrawerDestination('Reading History', Icons.history, '/library/history'),
    _DrawerDestination('Reading Lists', Icons.list_alt, '/library/lists'),
    _DrawerDestination(
      'Achievements',
      Icons.emoji_events_outlined,
      '/achievements',
    ),
    _DrawerDestination('Settings', Icons.settings_outlined, '/settings'),
    _DrawerDestination('Help and Support', Icons.help_outline, '/help'),
    _DrawerDestination('About', Icons.info_outline, '/about'),
    _DrawerDestination('Share', Icons.share_outlined, '/share', isStub: true),
    _DrawerDestination('Rate Us', Icons.star_outline, '/rate-us', isStub: true),
  ];

  @override
  Widget build(BuildContext context) {
    final String location = GoRouter.of(context)
        .routeInformationProvider
        .value
        .uri
        .path;

    return Drawer(
      width: AppSpacing.drawerWidth,
      backgroundColor: AppColors.transparent,
      surfaceTintColor: AppColors.transparent,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadiusDirectional.horizontal(
          end: Radius.circular(AppRadii.drawer),
        ),
      ),
      child: GlassContainer(
        borderRadius: AppRadii.drawer,
        border: false,
        child: SafeArea(
          child: Column(
            children: <Widget>[
              Padding(
                padding: const EdgeInsets.fromLTRB(
                  AppSpacing.xlarge,
                  AppSpacing.large,
                  AppSpacing.large,
                  AppSpacing.large,
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    Row(
                      children: <Widget>[
                        Container(
                          width: 52,
                          height: 52,
                          decoration: BoxDecoration(
                            color: AppColors.secondary,
                            borderRadius: BorderRadius.circular(AppRadii.card),
                          ),
                          child: const Icon(
                            Icons.auto_stories_outlined,
                            color: AppColors.deepTeal,
                          ),
                        ),
                        const SizedBox(width: AppSpacing.medium),
                        Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: <Widget>[
                            Text(
                              'BookVerse',
                              style: Theme.of(context).textTheme.titleLarge,
                            ),
                            Text(
                              'LOGO PLACEHOLDER',
                              style: Theme.of(context).textTheme.labelSmall
                                  ?.copyWith(
                                    color: AppColors.textSecondary,
                                    letterSpacing: 1,
                                  ),
                            ),
                          ],
                        ),
                      ],
                    ),
                    const SizedBox(height: AppSpacing.xlarge),
                    Row(
                      children: <Widget>[
                        const CircleAvatar(
                          backgroundColor: AppColors.secondary,
                          foregroundColor: AppColors.deepTeal,
                          child: Icon(Icons.person_outline),
                        ),
                        const SizedBox(width: AppSpacing.medium),
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: <Widget>[
                              Text(
                                'Reader (placeholder)',
                                style: Theme.of(context).textTheme.titleMedium,
                              ),
                              Text(
                                'Local profile · offline',
                                style: Theme.of(context).textTheme.bodySmall,
                              ),
                            ],
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
              const Divider(height: 1),
              Expanded(
                child: ListView.builder(
                  key: const ValueKey<String>('drawer-destinations'),
                  padding: const EdgeInsets.symmetric(
                    vertical: AppSpacing.small,
                  ),
                  itemCount: _destinations.length,
                  itemBuilder: (BuildContext context, int index) {
                    final _DrawerDestination destination = _destinations[index];
                    final bool selected = _isSelected(
                      destination.location,
                      location,
                    );
                    return Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: AppSpacing.small,
                        vertical: AppSpacing.xsmall,
                      ),
                      child: Material(
                        color: AppColors.transparent,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(AppRadii.card),
                        ),
                        clipBehavior: Clip.antiAlias,
                        child: ListTile(
                          key: ValueKey<String>('drawer-${destination.title}'),
                          selected: selected,
                          selectedTileColor: AppColors.secondary,
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(AppRadii.card),
                          ),
                          leading: Icon(destination.icon),
                          title: Text(destination.title),
                          trailing: destination.isStub
                              ? Text(
                                  'STUB',
                                  style: Theme.of(context).textTheme.labelSmall
                                      ?.copyWith(
                                        color: AppColors.textSecondary,
                                        letterSpacing: 1,
                                      ),
                                )
                              : null,
                          onTap: () {
                            Navigator.of(context).pop();
                            context.go(destination.location);
                          },
                        ),
                      ),
                    );
                  },
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  bool _isSelected(String destination, String location) {
    if (destination == '/') {
      return location == '/';
    }
    if (destination == '/library') {
      return location.startsWith('/library');
    }
    return destination == location;
  }
}

class _DrawerDestination {
  const _DrawerDestination(
    this.title,
    this.icon,
    this.location, {
    this.isStub = false,
  });

  final String title;
  final IconData icon;
  final String location;
  final bool isStub;
}
