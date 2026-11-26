import 'package:flutter/material.dart';

import '../../../core/theme/app_theme.dart';
import '../domain/book.dart';

class BookCover extends StatelessWidget {
  const BookCover({required this.book, this.width, this.height, super.key});

  final Book book;
  final double? width;
  final double? height;

  @override
  Widget build(BuildContext context) {
    final List<String> words = book.title
        .split(RegExp(r'\s+'))
        .where((String word) => word.isNotEmpty)
        .take(2)
        .toList();
    final String initials = words
        .map((String word) => word.characters.first.toUpperCase())
        .join();

    return Container(
      width: width,
      height: height,
      alignment: Alignment.center,
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: <Color>[AppColors.secondary, AppColors.primary],
        ),
        borderRadius: BorderRadius.circular(AppRadii.card),
      ),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: <Widget>[
          Text(
            initials,
            style: Theme.of(context).textTheme.headlineMedium?.copyWith(
              color: AppColors.deepTeal,
              fontWeight: FontWeight.w700,
            ),
          ),
          Text(
            'MOCK',
            style: Theme.of(context).textTheme.labelLarge
                ?.copyWith(color: AppColors.deepTeal, letterSpacing: 1.1),
          ),
        ],
      ),
    );
  }
}
