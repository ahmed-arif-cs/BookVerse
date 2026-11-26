import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../core/theme/app_theme.dart';
import '../shared/widgets/glass_container.dart';
import 'app_drawer.dart';

class AppShell extends StatelessWidget {
  const AppShell({required this.navigationShell, super.key});

  final StatefulNavigationShell navigationShell;

  static const List<String> _tabLocations = <String>[
    '/',
    '/discover',
    '/library',
    '/settings',
  ];

  @override
  Widget build(BuildContext context) {
    final routeListenable = GoRouter.of(context).routeInformationProvider;

    return AnimatedBuilder(
      animation: routeListenable,
      builder: (BuildContext context, Widget? child) {
        final Uri location = routeListenable.value.uri;
        final bool atHome =
            navigationShell.currentIndex == 0 && location.path == '/';

        return PopScope<Object?>(
          canPop: atHome,
          onPopInvokedWithResult: (bool didPop, Object? result) {
            if (!didPop && navigationShell.currentIndex != 0) {
              navigationShell.goBranch(0);
            } else if (!didPop && location.path != '/') {
              context.go('/');
            }
          },
          child: Scaffold(
            drawer: const AppDrawer(),
            appBar: AppBar(
              leading: Builder(
                builder: (BuildContext scaffoldContext) => IconButton(
                  tooltip: 'Open menu',
                  onPressed: () => Scaffold.of(scaffoldContext).openDrawer(),
                  icon: const Icon(Icons.menu),
                ),
              ),
              title: _appBarTitle(context, location.path),
              actions: <Widget>[
                IconButton(
                  tooltip: 'Search catalogue',
                  onPressed: () => context.go('/discover'),
                  icon: const Icon(Icons.search),
                ),
                Padding(
                  padding: const EdgeInsetsDirectional.only(
                    end: AppSpacing.large,
                  ),
                  child: Builder(
                    builder: (BuildContext scaffoldContext) => IconButton(
                      tooltip: 'Reader profile',
                      onPressed: () =>
                          Scaffold.of(scaffoldContext).openDrawer(),
                      icon: const Icon(Icons.person_outline),
                    ),
                  ),
                ),
              ],
            ),
            body: navigationShell,
            bottomNavigationBar: SafeArea(
              top: false,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(
                  AppSpacing.medium,
                  AppSpacing.small,
                  AppSpacing.medium,
                  AppSpacing.small,
                ),
                child: GlassContainer(
                  borderRadius: AppRadii.large,
                  padding: const EdgeInsets.symmetric(
                    horizontal: AppSpacing.small,
                  ),
                  child: NavigationBar(
                    selectedIndex: navigationShell.currentIndex,
                    onDestinationSelected: (int index) {
                      navigationShell.goBranch(
                        index,
                        initialLocation: index == navigationShell.currentIndex,
                      );
                    },
                    destinations: const <NavigationDestination>[
                      NavigationDestination(
                        key: ValueKey<String>('bottom-nav-Home'),
                        icon: Icon(Icons.home_outlined),
                        selectedIcon: Icon(Icons.home),
                        label: 'Home',
                      ),
                      NavigationDestination(
                        key: ValueKey<String>('bottom-nav-Discover'),
                        icon: Icon(Icons.explore_outlined),
                        selectedIcon: Icon(Icons.explore),
                        label: 'Discover',
                      ),
                      NavigationDestination(
                        key: ValueKey<String>('bottom-nav-Library'),
                        icon: Icon(Icons.local_library_outlined),
                        selectedIcon: Icon(Icons.local_library),
                        label: 'Library',
                      ),
                      NavigationDestination(
                        key: ValueKey<String>('bottom-nav-Settings'),
                        icon: Icon(Icons.settings_outlined),
                        selectedIcon: Icon(Icons.settings),
                        label: 'Settings',
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        );
      },
    );
  }

  Widget _appBarTitle(BuildContext context, String path) {
    if (path != '/') {
      return Text(_titleFor(path));
    }
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: <Widget>[
        const Icon(Icons.auto_stories_outlined, color: AppColors.primaryDark),
        const SizedBox(width: AppSpacing.small),
        Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            Text('BookVerse', style: Theme.of(context).textTheme.titleMedium),
            Text(
              'LOGO PLACEHOLDER',
              style: Theme.of(context).textTheme.labelSmall
                  ?.copyWith(color: AppColors.textSecondary),
            ),
          ],
        ),
      ],
    );
  }

  String _titleFor(String path) {
    if (path.startsWith('/book/')) {
      return 'Book Details';
    }
    if (path == '/') {
      return 'Home';
    }
    if (path == '/discover') {
      return 'Discover';
    }
    if (path.startsWith('/library')) {
      return 'My Library';
    }
    if (path == '/settings') {
      return 'Settings';
    }
    if (path.startsWith('/')) {
      final String segment = path.substring(1).split('/').first;
      return switch (segment) {
        'downloads' => 'Downloads',
        'achievements' => 'Achievements',
        'help' => 'Help and Support',
        'about' => 'About',
        'share' => 'Share',
        'rate-us' => 'Rate Us',
        _ => 'BookVerse',
      };
    }
    return _tabLocations[navigationShell.currentIndex];
  }
}
